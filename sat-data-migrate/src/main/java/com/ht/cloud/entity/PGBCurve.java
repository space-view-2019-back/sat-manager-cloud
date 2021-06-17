package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-16
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("b_curve")
public class PGBCurve implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-UUID
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 曲线代号
     */
    private String code;

    /**
     * 曲线含义描述
     */
    private String curveDesc;

    /**
     * 在曲线点表中的数量
     */
    private Integer pointNum;

    /**
     * 卫星id
     */
    private Long satelliteId;


}
