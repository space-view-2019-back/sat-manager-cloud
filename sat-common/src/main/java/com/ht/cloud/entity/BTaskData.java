package com.ht.cloud.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * <p>
 * 
 * </p>
 *
 * @author wh
 * @since 2022-03-24
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class BTaskData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 文件类型 1 遥测，数传
     */
    private Integer type;

    /**
     * 文件名称
     */
    private String name;

    /**
     * 文件大小
     */
    private Long size;

    /**
     * 文件路径类型（1-SFTP/FTP 2-OBS 3-本地）
     */
    private Integer pathType;

    /**
     * 若类型为FTP则填写b_ftp_config表id，其他类型视情况填写
     */
    private Long pathConfigId;

    /**
     * 文件路径
     */
    private String path;

    /**
     * 文件处理状态 0-未处理 1-下载中 2-处理中 3-处理成功 4-处理失败
     */
    private Integer status;

    /**
     * 文件入库时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime insertTime;

    /**
     * 文件最近操作时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /**
     * 任务类型 1-测控任务 2-数传任务 3-载荷任务
     */
    private Integer taskType;

    /**
     * 对应任务的任务id
     */
    private Long taskId;
    
    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 文件详情JSON（根据文件类型不同而不同）
     */
    private String detailJson;
    
    @TableField(exist = false)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    
    @TableField(exist = false)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    public BTaskData(Integer type, String name, Long size, Integer pathType, Long pathConfigId, String path,
        Integer status, LocalDateTime insertTime, LocalDateTime updateTime, Integer taskType, Long taskId) {
        super();
        this.type = type;
        this.name = name;
        this.size = size;
        this.pathType = pathType;
        this.pathConfigId = pathConfigId;
        this.path = path;
        this.status = status;
        this.insertTime = insertTime;
        this.updateTime = updateTime;
        this.taskType = taskType;
        this.taskId = taskId;
    }
}
