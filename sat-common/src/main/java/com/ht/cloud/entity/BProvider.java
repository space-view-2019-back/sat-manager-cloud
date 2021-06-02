package com.ht.cloud.entity;

import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author lijinghua
 * @since 2021-06-02
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BProvider implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    private String tarMark;

    private Boolean isDisable;

    private String enName;

    private String srcMark;


}
