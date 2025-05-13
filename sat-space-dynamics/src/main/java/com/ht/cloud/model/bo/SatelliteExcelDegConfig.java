package com.ht.cloud.model.bo;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BSatelliteDegConfig;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * <p>
 * 
 * </p>
 *
 * @author Wh
 * @since 2025-04-27
 */
@Getter
@Setter
@Accessors(chain = true)
public class SatelliteExcelDegConfig {


    @TableField("NORAD编码")
    private String satelliteTleNumber;


    @TableField("名称代号")
    private String satelliteCode;

    @TableField("基准星")
    private String refSatelliteCode;

    @TableField("是否存在基准星")
    private String refBic;

    @TableField("是否虚拟基准")
    private String refVir;

    @TableField("与基准星标称相位差deg")
    private double refRelativeDeg;

    @TableField("相对相位下边界deg")
    private double relativeLowerDeg;


    @TableField("相对相位上边界deg")
    private double relativeUpperDeg;


    @TableField("与基准星标称RAAN差deg")
    private double refRelativeRaanDeg;


    @TableField("相对RAAN下边界deg")
    private double relativeRaanLowerDeg;

    @TableField("相对RAAN上边界deg")
    private double relativeRaanUpperDeg;


    public BSatelliteDegConfig transEty(BSatellite satellite,BSatellite refSatellite) {
        BSatelliteDegConfig satelliteDegConfig = new BSatelliteDegConfig(refRelativeDeg,relativeLowerDeg,relativeUpperDeg,refRelativeRaanDeg,relativeRaanLowerDeg,relativeRaanUpperDeg);
        satelliteDegConfig.setSatelliteId(satellite.getId());
        if(ObjectUtil.isNotNull(refSatellite)){
            satelliteDegConfig.setRefSatelliteId(refSatellite.getId());
        }
        satelliteDegConfig.setEnableFlag(true);
        return satelliteDegConfig;
    }


}
