package com.ht.cloud.entity;

import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-02
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BConstellation implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    private Long id;

    /**
     * 星座名
     */
    private String constellationName;

    /**
     * 星座描述
     */
    private String constellationDesc;


}
