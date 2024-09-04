package com.ht.cloud.model.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.model.entity.BCurvePoint;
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
public class IntgCurvePoint {


    /**
     * 主键-UUID
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 曲线表id
     */
    private String curveId;

    /**
     * X轴坐标
     */
    private String pointX;

    /**
     * Y轴坐标
     */
    private String pointY;


    public static IntgCurvePoint transEntity(BCurvePoint item) {
        return new IntgCurvePoint(item.getId(), item.getCurveId(), item.getPointX().toString(), item.getPointY().toString());
    }

    public IntgCurvePoint(String id, String curveId, String pointX, String pointY) {
        this.id = id;
        this.curveId = curveId;
        this.pointX = pointX;
        this.pointY = pointY;
    }
}
