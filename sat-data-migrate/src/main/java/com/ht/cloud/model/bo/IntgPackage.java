package com.ht.cloud.model.bo;

import com.ht.cloud.model.entity.BPackage;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class IntgPackage {

    /**
     * 主键-雪花算法
     */
    private String id;

    /**
     * 星上包代号
     */
    private String pkgFlag;

    /**
     * 包长
     */
    private Integer pkgLen;

    /**
     * 包描述
     */
    private String pkgDesc;

    /**
     * 更新周期(毫秒)
     */
    private Integer updateTime;

    /**
     * 程序所用包代号
     */
    private String pkgCode;

    /**
     * 系统代号
     */
    private String sysCode;

    /**
     * b_satellite表id
     */
    private String satelliteId;

    public static IntgPackage transEntity(BPackage bPackage) {
        IntgPackage entity = new IntgPackage();
        entity.setId(bPackage.getId().toString());
        entity.setPkgLen(bPackage.getPkgLen());
        entity.setUpdateTime(bPackage.getUpdateTime());
        entity.setPkgFlag(bPackage.getPkgFlag());
        entity.setPkgCode(bPackage.getPkgCode());
        entity.setSysCode(bPackage.getSysCode());
        entity.setPkgDesc(bPackage.getPkgDesc());
        entity.setSatelliteId(bPackage.getSatelliteId().toString());
        return entity;
    }


}