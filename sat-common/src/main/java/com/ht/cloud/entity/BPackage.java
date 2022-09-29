package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2020-07-01
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BPackage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-UUID
     */
    @TableId(type = IdType.ASSIGN_UUID)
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
     * b_satellite表id
     */
    private Long satelliteId;

    /* 自定义参数 */
    @TableField(exist = false)
    private List<BParam> bParamList;

    /**
     * 该包下是否已有参数被订阅
     */
    @TableField(exist = false)
    private Boolean isParamSubscribe;

    /**
     * 自定义包
     */
    @TableField(exist = false)
    private BCustomizedPackage customizedPackage;

    @TableField(exist = false)
    private int sort = 0;

    @TableField(exist = false)
    private String tempPackageName;

    @TableField(exist = false)
    private String showPackageName;

    /**
     * 将BCustomizedPackage对象转换为BPackage对象
     */
    public static BPackage convertBCustomizedPackage(BCustomizedPackage customizedPackage) {
        BPackage pkg = new BPackage();
        pkg.setId(customizedPackage.getId().toString());
        pkg.setPkgCode(customizedPackage.getPkgCode());
        pkg.setPkgDesc("_"+customizedPackage.getPkgDesc());
        pkg.setSatelliteId(customizedPackage.getSatelliteId());
        pkg.setCustomizedPackage(customizedPackage);
        pkg.setSort(1);
        pkg.setTempPackageName(customizedPackage.getId().toString());
        return pkg;
    }

    /**
     * 将RUserSubscribeGroup对象转换为BPackage对象
     */
    public static BPackage convertRUserSubscribeGroup(RUserSubscribeGroup ety) {
        BPackage pkg = new BPackage();
        pkg.setId(ety.getId().toString());
        pkg.setPkgCode(ety.getGroupName());
        pkg.setPkgDesc("");
        pkg.setSatelliteId(ety.getSatelliteId());
        pkg.setTempPackageName(pkg.getId());
        pkg.setSort(2);
        return pkg;
    }

    public String getPackageCode(){
        if(null == customizedPackage){
            return pkgCode;
        }
        return customizedPackage.getId().toString();
    }

}