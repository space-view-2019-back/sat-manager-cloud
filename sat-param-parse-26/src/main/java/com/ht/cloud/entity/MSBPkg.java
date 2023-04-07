package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import java.io.Serializable;
import java.util.Date;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-16
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("B_PKG")
public class MSBPkg implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId("GU_ID")
    private String guId;

    @TableField("PKG_FLAG")
    private String pkgFlag;

    @TableField("PKG_LEN")
    private Integer pkgLen;

    @TableField("SUB_FLAG")
    private String subFlag;

    @TableField("PKG_DESC")
    private String pkgDesc;

    @TableField("UPDATE_TIME")
    private Integer updateTime;

    @TableField("VALID_FLAG")
    private Integer validFlag;

    @TableField("INHERIT_TYPE")
    private Integer inheritType;

    @TableField("MODIFY_DATE")
    private Date modifyDate;

    @TableField("MODIFY_USER")
    private String modifyUser;

    @TableField("MODIFY_DESC")
    private String modifyDesc;

    @TableField("PKG_CODE")
    private String pkgCode;

    @TableField("SUB_MASK")
    private String subMask;

    @TableField("SUB_POS")
    private Integer subPos;


}
