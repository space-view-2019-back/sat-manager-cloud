package com.ht.cloud.entity;

import java.io.Serializable;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BProvider implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    private String enName;

    private String srcMark;
    
    private String tarMark;

    private Boolean isDisable;
}
