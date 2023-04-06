package com.sat.properties;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Getter
@Setter
@ConfigurationProperties(prefix = "sat-ftp")
public class SatFtpProperties {
    private String ftpHost;
    private Integer ftpPort;
    private String ftpUser;
    private String ftpPwd;
    private String scanPath;
    private String scanReg;
    private String uploadPath;
}
