package com.ht.cloud.model.bo;

import com.ht.cloud.model.entity.BCurve;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-25
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class IntgCurve {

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
    private String pointNum;

    public static IntgCurve transEntity(BCurve item) {
        return new IntgCurve(item.getId(), item.getCode(), item.getCurveDesc(), item.getPointNum().toString());
    }

    public IntgCurve(String id, String code, String curveDesc, String pointNum) {
        this.id = id;
        this.code = code;
        this.curveDesc = curveDesc;
        this.pointNum = pointNum;
    }
}
