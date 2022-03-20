package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.ftp.AbstractFtp;
import cn.hutool.extra.ftp.Ftp;
import cn.hutool.extra.ftp.FtpConfig;
import cn.hutool.extra.ftp.FtpMode;
import cn.hutool.extra.ssh.Sftp;
import com.ht.cloud.entity.BFtpConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * @program: sat-manager-cloud
 * @description: FTP/SFTP工具类
 * @author: JiachengLai
 * @create: 2022-02-14
 **/

public class FtpUtil {
    /**
     * @param ftpConfig b_ftp_config表数据
     */
    public static AbstractFtp create(BFtpConfig ftpConfig) {
        String host = ftpConfig.getHost();
        Integer port = ftpConfig.getPort();
        String username = ftpConfig.getFtpUser();
        String password = ftpConfig.getFtpPwd();

        if (port.equals(21)) {
            return new Ftp(host, port, username, password, StandardCharsets.UTF_8);
        } else if (port.equals(22)) {
            return new Sftp(new FtpConfig(host, port, username, password, StandardCharsets.UTF_8));
        } else {
            throw new RuntimeException("ftp端口错误！");
        }
    }

    /**
     * @param ftpConfig b_ftp_config表数据
     */
    public static Ftp createFtp(BFtpConfig ftpConfig, FtpMode ftpMode) {
        String host = ftpConfig.getHost();
        Integer port = ftpConfig.getPort();
        String username = ftpConfig.getFtpUser();
        String password = ftpConfig.getFtpPwd();
        return new Ftp(new FtpConfig(host, port, username, password, StandardCharsets.UTF_8), ftpMode);
    }

    /**
     * @param ftp AbstractFtp对象
     */
    public static Boolean close(AbstractFtp ftp) {
        if (ObjectUtil.isNull(ftp)) {
            return false;
        }

        try {
            ftp.close();
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
        return true;
    }
}
