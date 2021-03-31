package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-17
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BTelemetryFormat implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键int8-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 遥测帧对应正则表达式
     */
    private String frameRegex;

    /**
     * 遥测包对应正则表达式
     */
    private String packageRegex;

    /**
     * 遥测帧对应解析配置（json方式存储）
     */
    private String frameConfig;

    /**
     * 遥测包对应解析配置（json方式存储）
     */
    private String packageConfig;

    /**
     * 遥测帧对应的类别（通过帧类型名找到对应的处理类）
     */
    private String frameType;

    /**
     * 对应的b_satellite表id
     */
    private Long satelliteId;


}
