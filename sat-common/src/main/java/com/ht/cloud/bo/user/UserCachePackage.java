package com.ht.cloud.bo.user;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class UserCachePackage implements Serializable, Cloneable {
    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 包描述
     */
    private String pkgDesc;

    /**
     * 程序所用包代号
     */
    private String pkgCode;

    /**
     * b_satellite表id
     */
    @JsonIgnore
    private Long satelliteId;

    /**
     * 是否为自定义
     */
    private Boolean customized;

    private List<UserCacheParam> cacheParamList = new ArrayList<>();


    public static UserCachePackage newCachePackage(BPackage bPackage){
        UserCachePackage userCache = new UserCachePackage();
        userCache.setPkgCode(bPackage.getPkgCode());
        userCache.setId(bPackage.getId());
        userCache.setSatelliteId(bPackage.getSatelliteId());
        userCache.setPkgDesc(bPackage.getPkgDesc());
        userCache.setCustomized(ObjectUtil.isNotNull(bPackage.getCustomizedPackage()));
        return  userCache;
    }

    public String getPackageInfo(){
        return getPkgCode()+getPkgDesc();
    }

}
