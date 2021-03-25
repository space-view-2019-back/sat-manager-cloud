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
 * @author wh
 * @since 2021-03-24
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BInstructionFormat implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private Long id;

    /**
     * 指令对应解析配置（json方式存储）
     */
    private String frameConfig;

    /**
     * 指令对应的类别（通过指令型名找到对应的处理类）
     */
    private String frameType;

    /**
     * 对应的b_satellite表id
     */
    private Long satelliteId;


}
