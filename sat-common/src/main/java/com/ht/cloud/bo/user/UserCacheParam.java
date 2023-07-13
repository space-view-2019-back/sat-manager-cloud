package com.ht.cloud.bo.user;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.enums.ParamValueTypeEnum;
import com.ht.cloud.enums.ProcIdTypeEnum;
import com.ht.cloud.enums.RawValueTypeEnum;
import com.ht.cloud.utils.RegexUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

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
public class UserCacheParam implements Serializable, Cloneable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 参数代号
     */
    private String paraCode;

    /**
     * 参数名
     */
    private String paraName;

    /**
     * b_satellite表id
     */
    @JsonIgnore
    private Long satelliteId;

    @JsonIgnore
    private Long pkgId;

    /**
     * 是否为自定义
     */
    private Boolean customized;

    /**
     * 处理方法
     */
    private ProcIdTypeEnum procId;

    /**
     * 处理描述
     */
    private String procDesc;

    /**
     * 参考 BParam的type
     */
    private Integer type;

    public static UserCacheParam newCacheParam(BParam param){
        UserCacheParam userCacheParam = new UserCacheParam();
        userCacheParam.setId(param.getId());
        userCacheParam.setParaCode(param.getParaCode());
        userCacheParam.setPkgId(param.getPkgId());
        userCacheParam.setProcId(param.getProcId());
        userCacheParam.setParaName(param.getParaName());
        userCacheParam.setProcDesc(param.getProcDesc());
        userCacheParam.setSatelliteId(param.getSatelliteId());
        userCacheParam.setCustomized(ObjectUtil.isNotNull(param.getCustomizedParam()));
        userCacheParam.setType(1);
        return  userCacheParam;
    }

    public String getParaInfo(){
        return getParaCode()+"_"+getProcDesc();
    }


}
