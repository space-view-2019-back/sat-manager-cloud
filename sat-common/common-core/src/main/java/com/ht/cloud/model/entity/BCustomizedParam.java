package com.ht.cloud.model.entity;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.model.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.model.enums.ParamValueTypeEnum;
import com.ht.cloud.model.enums.ProcIdTypeEnum;
import com.ht.cloud.model.enums.RawValueTypeEnum;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2022-06-22
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BCustomizedParam implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 参数代号
     */
    private String paraCode;

    /**
     * 参数名称
     */
    private String paraName;

    /**
     * 解析类型
     */
    private CustomizedParamHandleTypeEnum handleType;

    /**
     * 解析描述，具体内容取决于解析类型
     */
    private String handleDesc;

    /**
     * 参数单位
     */
    private String paraUnit;

    /**
     * 卫星id，对应b_satellite
     */
    private Long satelliteId;

    /**
     * 参数用户，对应s_user，有用户id则为用户私有的，无用户id则为公共的
     */
    private Long userId;

    /**
     * 自定义遥测包id，对应b_customized_package
     */
    private Long customizedPackageId;

    /**
     * 解析器
     */
    private String parser;

    /**
     * 健康状态判读时是否与上一圈比较
     */
    private Boolean isCompareWithPrevious;

    /**
     * 将BParam对象转换为BCustomizedParam对象
     */
    public static BCustomizedParam convertBParam(BParam param) {
        Map<String, Object> handleDescMap = new LinkedHashMap<>();
        handleDescMap.put("rawValueType", param.getRawValueType());
        handleDescMap.put("paraValueType", param.getParaValueType());
        handleDescMap.put("paraOffset", param.getParaOffset());
        handleDescMap.put("paraLen", param.getParaLen());
        handleDescMap.put("paraMask", param.getParaMask());
        handleDescMap.put("procId", param.getProcId());
        handleDescMap.put("procDesc", param.getProcDesc());

        BCustomizedParam customizedParam = new BCustomizedParam();
        customizedParam.setId(param.getId());
        customizedParam.setParaCode(param.getParaCode());
        customizedParam.setParaName(param.getParaName());
        customizedParam.setHandleType(CustomizedParamHandleTypeEnum.PROTOCOL);
        customizedParam.setHandleDesc(JacksonUtil.toJsonString(handleDescMap));
        customizedParam.setParaUnit(param.getParaUnit());
        customizedParam.setSatelliteId(param.getSatelliteId());
        customizedParam.setCustomizedPackageId(null);
        customizedParam.setIsCompareWithPrevious(param.getIsCompareWithPrevious());
        return customizedParam;
    }

    /**
     * 校验协议类型自定义参数的handleDesc字段是否完整
     */
    public static BParam validateProtocolHandleDesc(BCustomizedParam customizedParam) throws Exception {
        if (!CustomizedParamHandleTypeEnum.PROTOCOL.equals(customizedParam.getHandleType())) {
            throw new RuntimeException("自定义参数类型不为协议解析！");
        }

        String handleDesc = customizedParam.getHandleDesc();
        if (StrUtil.isEmpty(handleDesc)) {
            throw new RuntimeException("自定义参数handleDesc不能为空！");
        }
        BParam param = JacksonUtil.parseObject(handleDesc, BParam.class);
        RawValueTypeEnum rawValueType = param.getRawValueType();
        if (ObjectUtil.isNull(rawValueType)) {
            throw new RuntimeException("rawValueType字段不能为空！");
        }
        ParamValueTypeEnum paraValueType = param.getParaValueType();
        if (ObjectUtil.isNull(paraValueType)) {
            throw new RuntimeException("paraValueType字段不能为空！");
        }
        Integer paraLen = param.getParaLen();
        if (ObjectUtil.isNull(paraLen)) {
            throw new RuntimeException("paraLen字段不能为空！");
        }
        Integer paraOffset = param.getParaOffset();
        if (ObjectUtil.isNull(paraOffset)) {
            throw new RuntimeException("paraOffset字段不能为空！");
        }
        String paraMask = param.getParaMask();
        if (ObjectUtil.isNull(paraMask)) {
            throw new RuntimeException("paraMask字段不能为空！");
        }
        if (!paraMask.startsWith("0x")) {
            throw new RuntimeException("paraMask字段格式错误！");
        }
        ProcIdTypeEnum procId = param.getProcId();
        if (ObjectUtil.isNull(procId)) {
            throw new RuntimeException("procId字段不能为空！");
        }
        String procDesc = param.getProcDesc();
        if (ObjectUtil.isNull(procDesc)) {
            throw new RuntimeException("procDesc字段不能为空！");
        }
        return param;
    }
}
