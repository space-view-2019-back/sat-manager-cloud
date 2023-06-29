package com.ht.cloud.bo;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.enums.DataBasesType;
import com.ht.cloud.utils.ToolsUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Objects;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AitDataSourceProperty {

    /**
     * 驱动名称
     */
    private String driverClassName;
    /**
     * JDBC url 地址
     */
    private String url;
    /**
     * JDBC 用户名
     */
    private String username;
    /**
     * JDBC 密码
     */
    private String password;

    /**
     * 域名
     */
    private String host;

    /**
     * 端口
     */
    private Integer port;

    /**
     * 数据库
     */
    private String dataBases;

    /**
     * 锁
     */
    private String lockKey;

    private DataBasesType dbType;

    public void init(){
        if(DataBasesType.SQLSERVER.equals(dbType)){
            //jdbc:sqlserver://116.205.233.38;DatabaseName=HT2GLOBAL @@@@@@@@@@@@@@
            this.host = "119.3.173.238";
            if(ObjectUtil.isEmpty(port)){
                this.url = String.format("jdbc:%s://%s;DatabaseName=%s",dbType.getType(),host,dataBases);
            }else{
                this.url = String.format("jdbc:%s://%s:%s;DatabaseName=%s",dbType.getType(),host,port,dataBases);
            }
        }else{
            this.host = "124.70.89.186";
            this.url = String.format("jdbc:%s://%s:%s/%s",dbType.getType(),host,port,dataBases);
        }
        this.driverClassName = dbType.getDriverClassName();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AitDataSourceProperty)) return false;
        AitDataSourceProperty that = (AitDataSourceProperty) o;
        return Objects.equals(username, that.username) && Objects.equals(password, that.password) && Objects.equals(host, that.host) && Objects.equals(port, that.port) && Objects.equals(dataBases, that.dataBases);
    }

    @Override
    public int hashCode() {
        return Objects.hash(username, password, host, port, dataBases);
    }
}
