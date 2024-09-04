package com.ht.cloud.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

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
public class SUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    private Long id;

}
