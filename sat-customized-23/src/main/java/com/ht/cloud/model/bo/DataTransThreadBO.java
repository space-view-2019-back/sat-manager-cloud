package com.ht.cloud.model.bo;

import com.ht.cloud.model.entity.BFtpConfig;
import com.ht.cloud.model.entity.BSatellite;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataTransThreadBO {

    private String srcPath;

    private String copyPath;

    private BFtpConfig ftpConfig;

    private BSatellite satellite;

    @Builder.Default
    private boolean onlyHandleAis = false;

    public DataTransThreadBO(String srcPath, String copyPath, BFtpConfig ftpConfig, BSatellite satellite) {
        this.srcPath = srcPath;
        this.copyPath = copyPath;
        this.ftpConfig = ftpConfig;
        this.satellite = satellite;
    }
}
