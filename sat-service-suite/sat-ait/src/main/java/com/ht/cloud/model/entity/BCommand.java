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
 * @since 2022-11-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("B_COMMAND")
public class BCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId("CMD_GUID")
    private Long cmdGuid;

    @TableField("PARENT_GUID")
    private Long parentGuid;

    @TableField("CMD_CLASS_GUID")
    private Long cmdClassGuid;

    @TableField("CMD_CODE")
    private String cmdCode;

    @TableField("CMD_NAME")
    private String cmdName;

    @TableField("TYPE_ID")
    private Integer typeId;

    @TableField("CMD_FILE")
    private Long cmdFile;

    @TableField("CMD_LENG")
    private Integer cmdLeng;

    @TableField("CMD_CONTENT")
    private String cmdContent;

    @TableField("SEND_FLAG")
    private Integer sendFlag;

    @TableField("DFT_PRE_GUID")
    private Long dftPreGuid;

    @TableField("DFT_NEXT_GUID")
    private Long dftNextGuid;

    @TableField("STLT_CODE")
    private String stltCode;

    @TableField("UPDATE_DESC")
    private String updateDesc;

    @TableField("UPDATEUSER_GUID")
    private Long updateuserGuid;

    @TableField("UPDATE_DATE")
    private LocalDateTime updateDate;

    @TableField("INHERIT_TYPE")
    private Integer inheritType;


}
