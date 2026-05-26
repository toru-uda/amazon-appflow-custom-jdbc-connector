// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package org.custom.connector.jdbc.config;

import com.amazonaws.appflow.custom.connector.model.connectorconfiguration.auth.AuthParameter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JDBCAuthConfigTest {
  @Test
  void exposesSqliteAsTheOnlySupportedDriver() {
    JDBCAuthConfig config = new JDBCAuthConfig();

    List<AuthParameter> parameters = config.authParameters();
    AuthParameter driver = parameters.stream()
      .filter(parameter -> parameter.key().equals("driver"))
      .findFirst()
      .orElseThrow();

    assertEquals(List.of("sqlite"), driver.connectorSuppliedValues());
  }

  @Test
  void keepsCompatibilityFieldsOptionalForSqlite() {
    JDBCAuthConfig config = new JDBCAuthConfig();

    List<AuthParameter> parameters = config.authParameters();
    AuthParameter database = parameters.stream().filter(parameter -> parameter.key().equals("database")).findFirst().orElseThrow();
    AuthParameter hostname = parameters.stream().filter(parameter -> parameter.key().equals("hostname")).findFirst().orElseThrow();
    AuthParameter port = parameters.stream().filter(parameter -> parameter.key().equals("port")).findFirst().orElseThrow();
    AuthParameter username = parameters.stream().filter(parameter -> parameter.key().equals("username")).findFirst().orElseThrow();
    AuthParameter password = parameters.stream().filter(parameter -> parameter.key().equals("password")).findFirst().orElseThrow();

    assertTrue(database.required());
    assertFalse(hostname.required());
    assertFalse(port.required());
    assertFalse(username.required());
    assertFalse(password.required());
  }
}