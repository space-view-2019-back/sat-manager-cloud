package com.ht.cloud.entity;

import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BInstructionFormat implements Serializable {

    private static final long serialVersionUID = 1L;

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
