package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2022-08-26
 */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class BError implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 故障编号
     */
    private String code;

    /**
     * 故障名称
     */
    private String name;

    /**
     * 责任分系统（数据间逗号隔开）
     */
    private String mainSystem;

    /**
     * 相关分系统（数据间逗号隔开）
     */
    private String relatedSystem;

    /**
     * 预设故障等级，与文档对应（1-灾难性故障 2-关键性故障 3-非主要故障 4-轻度故障）
     */
    private Integer presetLevel;

    /**
     * 运管系统故障等级
     */
    private Integer level;

    /**
     * 处理优先级
     */
    private Integer priority;

    /**
     * 故障添加时间
     */
    private LocalDateTime insertTime;

    /**
     * 故障近期发生时间（未发生即为空）
     */
    private LocalDateTime lastOccurrenceTime;

    /**
     * 卫星id
     */
    private Long satelliteId;


}
