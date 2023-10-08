package com.ht.cloud.model.entity;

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
 * @author JiachengLai
 * @since 2020-11-02
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BParamJudge implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * b_param表id，当前判断参数的id
     */
    private String judgeParamId;

    /**
     * 1-门限类 2-状态类（desc中填正常状态，非正常状态则报错）3-状态类（desc中填异常状态，为异常状态则报错）4-随时间变化类（desc中填正常状态，非正常状态则报错） 5-随时间变化类（desc中填异常状态，为异常状态则报错）
     */
    private Integer judgeType;

    /**
     * 当judge_type为门限类时desc为空
     */
    private String judgeDesc;

    /**
     * b_param表id
     */
    private String paramId;

}
