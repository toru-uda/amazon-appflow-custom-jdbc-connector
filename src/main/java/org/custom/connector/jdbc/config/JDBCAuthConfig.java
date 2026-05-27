// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package org.custom.connector.jdbc.config;

import com.amazonaws.appflow.custom.connector.model.connectorconfiguration.auth.AuthParameter;
import com.amazonaws.appflow.custom.connector.model.connectorconfiguration.auth.CustomAuthConfig;
import com.amazonaws.appflow.custom.connector.model.connectorconfiguration.auth.ImmutableAuthParameter;

import java.util.Arrays;
import java.util.List;

public class JDBCAuthConfig implements CustomAuthConfig {

  @Override
  public String authenticationType() {
    return "JDBC";
  }

  @Override
  public List<AuthParameter> authParameters() {
    AuthParameter driver = ImmutableAuthParameter.builder()
      .key("driver")
      .label("Driver")
      .description("Database driver. Only sqlite is supported.")
      .addConnectorSuppliedValues("sqlite")
      .required(true)
      .sensitiveField(false)
      .build();

    AuthParameter hostname = ImmutableAuthParameter.builder()
      .key("hostname")
      .label("Hostname")
      .description("Unused for SQLite. Kept only for configuration compatibility.")
      .required(false)
      .sensitiveField(false)
      .build();
    AuthParameter port = ImmutableAuthParameter.builder()
      .key("port")
      .label("Port")
      .description("Unused for SQLite. Kept only for configuration compatibility.")
      .required(false)
      .sensitiveField(false)
      .build();

    AuthParameter database = ImmutableAuthParameter.builder()
      .key("database")
      .label("Database Path")
      .description("SQLite database file path on the Lambda runtime, for example /tmp/app.db")
      .required(true)
      .sensitiveField(false)
      .build();
    AuthParameter username = ImmutableAuthParameter.builder()
      .key("username")
      .label("Username")
      .description("Unused for SQLite. Kept only for configuration compatibility.")
      .required(false)
      .build();
    AuthParameter password = ImmutableAuthParameter.builder()
      .key("password")
      .label("Password")
      .description("Unused for SQLite. Kept only for configuration compatibility.")
      .required(false)
      .sensitiveField(true)
      .build();

    return Arrays.asList(driver, hostname, port, username, password, database);
  }
}
