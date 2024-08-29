package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ht.cloud.utils.StrUtil;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author wh
 * @since 2024-08-21
 */
@Getter
@Setter
@TableName("b_ais_history")
public class BAisHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * ID
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 文件名
     */
    private String fileName;


    /**
     * 文件大小
     */
    private Long fileSize;

    /**
     * OBS路径
     */
    private String obsPath;

    /**
     * 数据来源：	1：23所	2：TM数传	3：DFH文件扫描	4：数据补录
     */
    private Integer sourceType;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 有效文件
     */
    private Boolean valid;

    /**
     * 最后推送时间
     */
    private LocalDateTime lastPushTime;

    public String showName() {
        String[] fileNames = fileName.split("_");
        return fileNames[3].substring(4) + StrUtil.COLON + fileNames[4].substring(0, 2);
    }
}
