package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserParamBO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * user表id
     */
    private Long userId;

    /**
     * 用户订阅卫星参数ID
     */
    private Long paramId;
    /**
     * 用户订阅卫星id
     */
    private Long satelliteId;
    /**
     * 参数code
     */
    private String paraCode;
    /**
     * 参数名
     */
    private String paraName;
    /**
     * 卫星名
     */
    private String satelliteName;

}

