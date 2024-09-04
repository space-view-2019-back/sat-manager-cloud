package com.ht.cloud.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;


@Getter
@AllArgsConstructor
public enum DataBasesType {

    POSTGRESQL ("postgresql","org.postgresql.Driver"),
    SQLSERVER ("sqlserver","com.microsoft.sqlserver.jdbc.SQLServerDriver");

    private String type;

    private String driverClassName;

}
