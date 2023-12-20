package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.model.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.model.enums.ProcIdTypeEnum;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Data
public class BParam implements Serializable, Cloneable {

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
     * 系统代号
     */
    private String sysCode;

    /**
     * 参数名
     */
    private String paraName;

    /**
     * 字节长度
     */
    private Integer paraLen;

    /**
     * 字节偏移量
     */
    private Integer paraOffset;

    /**
     * 掩码
     */
    private String paraMask;

    /**
     * 掩码
     */
    @TableField(exist = false)
    private Long paraMaskLong;

    /**
     * 处理描述
     */
    private String procDesc;

    /**
     * 处理方法（放在procDesc之后等待其先初始化）
     */
    private ProcIdTypeEnum procId;

    /**
     * 更新周期(毫秒值)
     */
    private Integer updateTime;

    /**
     * 单位
     */
    private String paraUnit;

    /**
     * 归类类型（1：遥测；2：数传；3：自定义；）
     */
    private Integer categoryType;

    /**
     * 最小值
     */
    private Double minValue;

    /**
     * 最大值
     */
    private Double maxValue;

    /**
     * 参数所属卫星id
     */
    private Long satelliteId;

    /**
     * 健康状态判读时是否与上一圈比较
     */
    private Boolean isCompareWithPrevious;

    /**
     * 遥测包id，对应b_package表id
     */
    private Long pkgId;

    /**
     * 参数所属卫星
     */
    @TableField(exist = false)
    private String satelliteName;

    /**
     * 是否订阅参数报警
     */
    @TableField(exist = false)
    private Boolean isParamErrorAlarm;

    /**
     * 是否订阅规则变更
     */
    @TableField(exist = false)
    private Boolean isParamRuleReminder;

    /**
     * 参数范围
     */
    @TableField(exist = false)
    private String paramRuleDesc;

    /**
     * 是否已被用户订阅
     */
    @TableField(exist = false)
    private Boolean isSubscribed;

    /**
     * 订阅组ID
     */
    @TableField(exist = false)
    private Long groupId;

    /**
     * 用户自定义参数
     */
    @TableField(exist = false)
    private BCustomizedParam customizedParam;

    /**
     * 参数类型  1：系统  2：自定义转换 3：参数订阅
     */
    @TableField(exist = false)
    private int type = 1;

    @TableField(exist = false)
    private String fromPackage;

    @TableField(exist = false)
    private String pkgCode;

    /**
     * 对应掩码字节起始位置
     */
    @TableField(exist = false)
    private Integer bitStart;

    /**
     * 对应掩码字节结束地址
     */
    @TableField(exist = false)
    private Integer bitEnd;

    /**
     * 描述类型键值对存储（用于描述类型遥测解析，在CacheService中被初始化）
     */
    @TableField(exist = false)
    private Map<Long, String> descriptionMap;

    /**
     * 参数是否与掩码值相与（掩码值全为F时无需与掩码值相与）
     */
    @TableField(exist = false)
    private Boolean needMask = true;

    /**
     * 处理类型excel映射
     */
    @TableField(exist = false)
    private Integer procType;

    public void setProcType(Integer procType) {
        this.procId = ProcIdTypeEnum.getEnumByType(procType);
    }

    public void setParaCode(String paraCode) {
        this.paraCode = paraCode;
        this.pkgCode = RegexUtil.getAll("[A-Z]+", paraCode).get(0);
    }

    public void setParaMask(String paraMask) {
        this.paraMask = paraMask;
        if (StrUtil.isBlank(paraMask)) {
            return;
        }
        paraMask = paraMask.replace("0x", "");
        String maskBin = HexUtil.hex2Bin(paraMask);
        this.setBitStart(maskBin.indexOf("1"));
        this.setBitEnd(maskBin.lastIndexOf("1") + 1);
        this.paraMaskLong = Long.parseLong(paraMask, 16);
        if (StrUtil.isAllCharsEqual(paraMask, 'F')) {
            this.setNeedMask(false);
        }
    }

    /**
     * 将BCustomizedParam对象转换为BParam对象
     */
    public static BParam convertBCustomizedParam(BCustomizedParam customizedParam) {
        Long satelliteId = customizedParam.getSatelliteId();
        String paraCode = customizedParam.getParaCode();
        BParam param = new BParam();
        try {
            /* 如果是协议类型参数校验handleDesc字段数据正确性 */
            if (CustomizedParamHandleTypeEnum.PROTOCOL.equals(customizedParam.getHandleType())) {
                param = BCustomizedParam.validateProtocolHandleDesc(customizedParam);
            }
        } catch (Exception e) {
            // 补全报错讯息
            throw new RuntimeException(String.format("卫星[%s]参数[%s]：%s", satelliteId, paraCode, e.getMessage()));
        }
        /* 补全缺失字段 */
        param.setId(customizedParam.getId());
        param.setParaCode(paraCode);
        param.setIsSubscribed(false);
        param.setParaName(customizedParam.getParaName());
        param.setParaUnit(customizedParam.getParaUnit());
        param.setSatelliteId(satelliteId);
        param.setIsCompareWithPrevious(customizedParam.getIsCompareWithPrevious());
        param.setCustomizedParam(customizedParam);
        param.setFromPackage(customizedParam.getCustomizedPackageId().toString());
        param.setType(2);
        param.setPkgId(customizedParam.getCustomizedPackageId());
        return param;
    }

}
