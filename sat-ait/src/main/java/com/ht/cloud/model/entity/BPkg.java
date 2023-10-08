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
 * 
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("B_PKG")
public class BPkg implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId("PKG_GUID")
    private Long pkgGuid;

    @TableField("PARENT_GUID")
    private Long parentGuid;

    @TableField("PKG_CODE")
    private String pkgCode;

    @TableField("PKG_FLAG")
    private String pkgFlag;

    @TableField("PKG_LEN")
    private Integer pkgLen;

    @TableField("SUB_MASK")
    private String subMask;

    @TableField("SUB_FLAG")
    private Integer subFlag;

    @TableField("PKG_DESC")
    private String pkgDesc;

    @TableField("UPDATE_TIME")
    private Integer updateTime;

    @TableField("VALID_FLAG")
    private Integer validFlag;

    @TableField("INHERIT_TYPE")
    private Integer inheritType;

    @TableField("MODIFY_DATE")
    private LocalDateTime modifyDate;

    @TableField("MODIFYUSER_GUID")
    private Long modifyuserGuid;

    @TableField("MODIFY_DESC")
    private String modifyDesc;


}
