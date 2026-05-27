// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package org.custom.connector.jdbc.client;

import com.amazonaws.appflow.custom.connector.model.metadata.DescribeEntityRequest;
import com.amazonaws.appflow.custom.connector.model.metadata.Entity;
import com.amazonaws.appflow.custom.connector.model.metadata.FieldDataType;
import com.amazonaws.appflow.custom.connector.model.metadata.FieldDefinition;
import com.amazonaws.appflow.custom.connector.model.metadata.ImmutableEntity;
import com.amazonaws.appflow.custom.connector.model.metadata.ImmutableFieldDefinition;
import com.amazonaws.appflow.custom.connector.model.metadata.ImmutableReadOperationProperty;
import com.amazonaws.appflow.custom.connector.model.metadata.ImmutableWriteOperationProperty;
import com.amazonaws.appflow.custom.connector.model.metadata.ListEntitiesRequest;
import com.amazonaws.appflow.custom.connector.model.query.QueryDataRequest;
import com.amazonaws.appflow.custom.connector.model.write.WriteDataRequest;
import com.amazonaws.appflow.custom.connector.model.write.WriteOperationType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class SQLiteClient implements JDBCClient {
  private static final Logger LOGGER = LoggerFactory.getLogger(SQLiteClient.class);
  private final ObjectMapper objectMapper = new ObjectMapper();
  private Connection conn = null;
  private final Map<String, String> credentials;

  public SQLiteClient(final Map<String, String> creds) {
    credentials = creds;
  }

  @Override
  public List<WriteOperationType> getWriteOperations() {
    List<WriteOperationType> writeOperationTypes = new ArrayList<>();
    writeOperationTypes.add(WriteOperationType.UPSERT);
    writeOperationTypes.add(WriteOperationType.UPDATE);
    writeOperationTypes.add(WriteOperationType.INSERT);
    return writeOperationTypes;
  }

  @Override
  public List<Entity> getEntities(final ListEntitiesRequest request) throws SQLException {
    final List<Entity> records = new ArrayList<>();

    try (Connection connection = getConnection()) {
      DatabaseMetaData metaData = connection.getMetaData();
      String[] types = {"TABLE"};
      try (ResultSet tables = metaData.getTables(null, null, "%", types)) {
        while (tables.next()) {
          records.add(
            ImmutableEntity.builder()
              .entityIdentifier(tables.getString("TABLE_NAME"))
              .description(tables.getString("TABLE_NAME"))
              .label(tables.getString("TABLE_NAME"))
              .hasNestedEntities(false)
              .build());
        }
      }
    }

    return records;
  }

  @Override
  public List<FieldDefinition> getFieldDefinitions(final DescribeEntityRequest request) throws SQLException {
    final List<FieldDefinition> fieldDefinitions = new ArrayList<>();
    String sql = String.format("PRAGMA table_info(%s)", quoteIdentifier(request.entityIdentifier()));

    try (Connection connection = getConnection();
         Statement statement = connection.createStatement();
         ResultSet rs = statement.executeQuery(sql)) {
      while (rs.next()) {
        boolean primaryKey = rs.getInt("pk") == 1;
        fieldDefinitions.add(ImmutableFieldDefinition.builder()
          .fieldName(rs.getString("name"))
          .dataType(mapFieldType(rs.getString("type")))
          .dataTypeLabel(rs.getString("type"))
          .label(rs.getString("name"))
          .isPrimaryKey(primaryKey)
          .readProperties(ImmutableReadOperationProperty.builder()
            .isQueryable(true)
            .isRetrievable(true)
            .build())
          .writeProperties(ImmutableWriteOperationProperty.builder()
            .isNullable(rs.getInt("notnull") == 0)
            .isUpdatable(true)
            .isCreatable(true)
            .isDefaultedOnCreate(primaryKey)
            .supportedWriteOperations(getWriteOperations())
            .build())
          .build());
      }
    }

    return fieldDefinitions;
  }

  @Override
  public Connection getConnection() throws SQLException {
    try {
      if (conn != null && conn.isValid(0) && !conn.isClosed()) {
        return conn;
      }
    } catch (SQLException e) {
      conn = null;
    }

    String databasePath = credentials.get("database");
    if (StringUtils.isBlank(databasePath)) {
      throw new SQLException("SQLite database path is required");
    }

    String uri = String.format("jdbc:sqlite:%s", databasePath);
    conn = DriverManager.getConnection(uri);
    return conn;
  }

  private FieldDataType mapFieldType(final String sqliteType) {
    if (StringUtils.isBlank(sqliteType)) {
      return FieldDataType.String;
    }

    String normalizedType = sqliteType.split("\\(")[0].trim().toUpperCase();
    switch (normalizedType) {
      case "INT":
      case "INTEGER":
      case "TINYINT":
      case "SMALLINT":
      case "MEDIUMINT":
        return FieldDataType.Integer;
      case "BIGINT":
      case "UNSIGNED BIG INT":
        return FieldDataType.BigInteger;
      case "REAL":
      case "DOUBLE":
      case "DOUBLE PRECISION":
      case "FLOAT":
      case "NUMERIC":
      case "DECIMAL":
        return FieldDataType.Double;
      case "BOOLEAN":
        return FieldDataType.Boolean;
      case "DATE":
        return FieldDataType.Date;
      case "DATETIME":
      case "TIMESTAMP":
        return FieldDataType.DateTime;
      case "BLOB":
        return FieldDataType.ByteArray;
      case "JSON":
        return FieldDataType.Map;
      case "TEXT":
      case "CHARACTER":
      case "VARCHAR":
      case "VARYING CHARACTER":
      case "NCHAR":
      case "NATIVE CHARACTER":
      case "NVARCHAR":
      case "CLOB":
      default:
        return FieldDataType.String;
    }
  }

  @Override
  public long getTotalData(final QueryDataRequest request) throws SQLException {
    StringBuilder sql = new StringBuilder(String.format(
      "SELECT COUNT(*) as cnt FROM %s",
      quoteIdentifier(request.entityIdentifier())
    ));

    if (request.filterExpression() != null) {
      sql.append(String.format(" WHERE %s", request.filterExpression()));
    }

    try (Connection connection = getConnection();
         Statement statement = connection.createStatement();
         ResultSet rs = statement.executeQuery(sql.toString())) {
      rs.next();
      return rs.getLong("cnt");
    }
  }

  @Override
  public List<String> queryData(final QueryDataRequest request) throws SQLException {
    List<String> records = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      String.format(
        "SELECT %s FROM %s",
        joinQuotedIdentifiers(request.selectedFieldNames()),
        quoteIdentifier(request.entityIdentifier())
      )
    );

    if (request.filterExpression() != null) {
      sql.append(String.format(" WHERE %s", request.filterExpression()));
    }

    if (request.maxResults() != null) {
      int nextToken = 0;
      if (request.nextToken() != null) {
        nextToken = Integer.parseInt(request.nextToken());
      }
      sql.append(String.format(" LIMIT %s OFFSET %s", request.maxResults(), nextToken));
    }

    try (Connection connection = getConnection();
         Statement statement = connection.createStatement();
         ResultSet rs = statement.executeQuery(sql.toString())) {
      while (rs.next()) {
        Map<String, String> row = new LinkedHashMap<>();
        for (int i = 0; i < request.selectedFieldNames().size(); i++) {
          row.put(request.selectedFieldNames().get(i), rs.getString(i + 1));
        }
        try {
          records.add(objectMapper.writeValueAsString(row));
        } catch (JsonProcessingException e) {
          throw new SQLException("Failed to serialize query result", e);
        }
      }
    }

    return records;
  }

  @Override
  public int[] writeData(final WriteDataRequest request) throws SQLException {
    JsonNode recordJson;

    try (Connection connection = getConnection();
         Statement statement = connection.createStatement()) {
      connection.setAutoCommit(true);

      for (String record : request.records()) {
        String sql;
        try {
          recordJson = objectMapper.readValue(record, JsonNode.class);
        } catch (JsonProcessingException e) {
          throw new IllegalArgumentException("Invalid record provided for Write operation. Record must be valid JSON", e);
        }

        List<String> keys = new ArrayList<>();
        Iterator<String> iterator = recordJson.fieldNames();
        iterator.forEachRemaining(keys::add);

        if (WriteOperationType.INSERT.equals(request.operation()) || WriteOperationType.UPSERT.equals(request.operation())) {
          sql = buildInsertSql(request.entityIdentifier(), keys, recordJson, WriteOperationType.UPSERT.equals(request.operation()));
        } else if (WriteOperationType.UPDATE.equals(request.operation())) {
          sql = buildUpdateSql(request, keys, recordJson);
        } else {
          throw new IllegalArgumentException("Unsupported write operation: " + request.operation());
        }
        statement.addBatch(sql);
      }

      return statement.executeBatch();
    }
  }

  private String buildInsertSql(
    final String entityIdentifier,
    final List<String> keys,
    final JsonNode recordJson,
    final boolean upsert
  ) {
    StringBuilder sql = new StringBuilder();
    if (upsert) {
      sql.append("INSERT OR REPLACE");
    } else {
      sql.append("INSERT");
    }

    sql.append(String.format(
      " INTO %s (%s) VALUES (%s)",
      quoteIdentifier(entityIdentifier),
      joinQuotedIdentifiers(keys),
      joinValues(keys, recordJson)
    ));
    return sql.toString();
  }

  private String buildUpdateSql(final WriteDataRequest request, final List<String> keys, final JsonNode recordJson) {
    if (Objects.requireNonNull(request.idFieldNames()).size() != 1) {
      throw new IllegalArgumentException("A single Id field is required for UPDATE operations in JDBC");
    }

    String recordIdKey = request.idFieldNames().get(0);
    String recordId = quoteValue(getValueFromRecord(recordJson, recordIdKey));
    StringBuilder sql = new StringBuilder(String.format("UPDATE %s SET ", quoteIdentifier(request.entityIdentifier())));

    for (int i = 0; i < keys.size(); i++) {
      String key = keys.get(i);
      String value = quoteValue(getValueFromRecord(recordJson, key));
      if (i > 0) {
        sql.append(", ");
      }
      sql.append(String.format("%s = %s", quoteIdentifier(key), value));
    }

    sql.append(String.format(" WHERE %s = %s", quoteIdentifier(recordIdKey), recordId));
    return sql.toString();
  }

  private String joinQuotedIdentifiers(final List<String> identifiers) {
    List<String> quoted = new ArrayList<>();
    for (String identifier : identifiers) {
      quoted.add(quoteIdentifier(identifier));
    }
    return String.join(",", quoted);
  }

  private String joinValues(final List<String> keys, final JsonNode recordJson) {
    List<String> values = new ArrayList<>();
    for (String key : keys) {
      values.add(quoteValue(getValueFromRecord(recordJson, key)));
    }
    return String.join(",", values);
  }

  private String quoteIdentifier(final String identifier) {
    return String.format("\"%s\"", identifier.replace("\"", "\"\""));
  }

  private String quoteValue(final String value) {
    if (value == null) {
      return "NULL";
    }
    return String.format("\"%s\"", StringEscapeUtils.escapeJava(value).replace("\"", "\\\""));
  }

  private String getValueFromRecord(final JsonNode jsonRecord, final String key) {
    if (Objects.isNull(jsonRecord) || Objects.isNull(jsonRecord.get(key))) {
      throw new IllegalArgumentException(key + " key is missing from JSON record but is required");
    }
    if (StringUtils.isEmpty(jsonRecord.get(key).textValue())) {
      return null;
    }
    return jsonRecord.get(key).textValue();
  }
}