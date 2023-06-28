package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import java.io.Serializable;

import com.ht.cloud.bo.AitDataSourceProperty;
import com.ht.cloud.enums.DataBasesType;
import com.ht.cloud.utils.ToolsUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("G_SATELITE")
public class GSatelite implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId("SATELITE_GUID")
    private Long sateliteGuid;

    @TableField("PARENT_GUID")
    private Long parentGuid;

    /**
     * 不能重复
     */
    @TableField("SATELITE_NAME")
    private String sateliteName;

    @TableField("SATELITE_CODE")
    private String sateliteCode;

    @TableField("SATELITE_NO")
    private Integer sateliteNo;

    /**
     * 不能重复
     */
    @TableField("SATELITE_SERIALNUM")
    private Long sateliteSerialnum;

    @TableField("SATELITE_F_NAME")
    private String sateliteFName;

    @TableField("SATELITE_F_IP")
    private String sateliteFIp;

    @TableField("SATELITE_F_PORT")
    private Integer sateliteFPort;

    @TableField("SATELITE_F_USER")
    private String sateliteFUser;

    @TableField("SATELITE_F_PWD")
    private String sateliteFPwd;

    @TableField("BACK_SATELITE_F_NAME")
    private String backSateliteFName;

    @TableField("BACK_SATELITE_F_IP")
    private String backSateliteFIp;

    @TableField("BACK_SATELITE_F_PORT")
    private Integer backSateliteFPort;

    @TableField("BACK_SATELITE_F_USER")
    private String backSateliteFUser;

    @TableField("BACK_SATELITE_F_PWD")
    private String backSateliteFPwd;

    @TableField("SATELITE_DESC")
    private String sateliteDesc;

    @TableField("UPDATE_TIME")
    private LocalDateTime updateTime;

    @TableField("USER_GUID")
    private Long userGuid;

    public AitDataSourceProperty transDataSource(){
        AitDataSourceProperty sourceProperty = AitDataSourceProperty.builder()
                .host(sateliteFIp)
                .port(sateliteFPort)
                .dbType(DataBasesType.POSTGRESQL)
                .password(sateliteFPwd)
                .username(sateliteFUser)
                .dataBases(sateliteFName)
                .build();
        sourceProperty.init();
        sourceProperty.setLockKey(ToolsUtils.getDataBasesLockName(sourceProperty.getDbType(),sateliteGuid));
        return sourceProperty;
    }

}
