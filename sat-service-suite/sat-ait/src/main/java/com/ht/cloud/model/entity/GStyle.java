package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 卫星型号，型号下包括批次，也可以直接包含卫星。
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("G_STYLE")
public class GStyle implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId("STYLE_GUID")
    private Long styleGuid;

    @TableField("STYLE_NAME")
    private String styleName;

    /**
     * 英文，数字，下划线，括弧。用户输入
     */
    @TableField("STYLE_CODE")
    private String styleCode;

    @TableField("STYLE_SERIALNUM")
    private Integer styleSerialnum;

    @TableField("STYLE_DESC")
    private String styleDesc;

    @TableField("STYLE_DB_NAME")
    private String styleDbName;

    @TableField("STYLE_DB_IP")
    private String styleDbIp;

    @TableField("STYLE_DB_PORT")
    private Integer styleDbPort;

    @TableField("STYLE_DB_USER")
    private String styleDbUser;

    @TableField("SYTLE_DB_PASS")
    private String sytleDbPass;

    @TableField("STYLE_F_NAME")
    private String styleFName;

    @TableField("STYLE_F_IP")
    private String styleFIp;

    @TableField("STYLE_F_PORT")
    private Integer styleFPort;

    @TableField("STYLE_F_USER")
    private String styleFUser;

    @TableField("STYLE_F_PWD")
    private String styleFPwd;

    @TableField("BACK_STYLE_F_NAME")
    private String backStyleFName;

    @TableField("BACK_STYLE_F_IP")
    private String backStyleFIp;

    @TableField("BACK_STYLE_F_PORT")
    private Integer backStyleFPort;

    @TableField("BACK_STYLE_F_USER")
    private String backStyleFUser;

    @TableField("BACK_SYTLE_F_PWD")
    private String backSytleFPwd;

    @TableField("UPDATE_TIME")
    private LocalDateTime updateTime;

    @TableField("USER_GUID")
    private Long userGuid;

    @TableField("STYLE_DB_DRIVER")
    private String styleDbDriver;

}
