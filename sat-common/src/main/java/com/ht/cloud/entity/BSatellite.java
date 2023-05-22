package com.ht.cloud.entity;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-01
 */
@Data
public class BSatellite implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 卫星名称（中文）
     */
    private String cnName;

    /**
     * 卫星名称（英文）
     */
    private String enName;

    /**
     * 美国航天部队分配给卫星的目录号
     */
    private String catalogNumber;

    /**
     * 地面站分配给卫星的目录号
     */
    private String stationCatalogNumber;

    /**
     * 在Cesium上显示的名称
     */
    private String labelName;

    /**
     * 是否启用(t-启动 f-禁用)
     */
    private Boolean status;

    /**
     * 发射时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime launchTime;

    /**
     * 卫星头像
     */
    private String avatar;

    /**
     * 额外信息
     */
    private String expInfo;

    /**
     * 退役时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime retireTime;


    /**
     * 卫星寿命
     */
    private LocalDateTime lifeTime;

    /**
     * 载荷开机时间,单位:秒
     */
    private Long payloadBootTimeLimit;

    /**
     * 数传开机时间,单位:秒
     */
    private Long dataTransmitBootTimeLimit;

    /**
     * 载荷与数传间隔时间,单位:秒
     */
    private Long payloadTransmitIntervalLimit;

    /**
     * 卫星所属星座ID,对应b_constellation表
     */
    private Long constellationId;

    /**
     * 卫星别名（主要用于前端展示使用）
     */
    private String alias;

    /**
     * 轨道倾角
     */
    private String orbitDip;

    /**
     * 轨道高度
     */
    private String orbitHeight;

    /**
     * 健康描述
     */
    private String healthDesc;

    /**
     * 实时星时偏移最大范围（秒）
     */
    private Integer realTimeOffsetRange;

    /**
     * 延时星时偏移最大范围（秒）
     */
    private Integer delayOffsetRange;

    /**
     * 视场横向角度
     */
    private Double horizontalAngle;

    /**
     * 视场纵向角度
     */
    private Double verticalAngle;

    /**
     * 视场最大侧摆角（正负）
     */
    private Double maxYawAngle;

    /**
     * 卫星识别码
     */
    private String signCode;

    /**
     * 指令虚拟信道识别字
     */
    private String instructionVirtualChannel;

    /**
     * 指令地址同步字
     */
    private String instructionSatelliteCode;

    /**
     * 指令异或字
     */
    private String instructionXorKey;

    /**
     * 指令方式字
     */
    private String instructionMethodCodeMap;

    /**
     * 文件数据处理配置
     */
    private String handleDataConfig;

    /**
     * 码速率配置
     */
    private String codeRateConfig;

    /**
     * 基准时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime baseTime;

    /**
     * 遥测解析配置
     */
    private String telemetryParseConfig;

    /**
     * 与地面站的轨道周期计数偏差
     */
    private Integer periodNumOffset;


    /**
     * 系统配置
     */
    private String systemConfig;

    /**
     * 是否故障
     */
    private boolean error;

    /**
     * 实时数传件通知地址
     */
    @TableField(exist = false)
    private String datNotifyUrl;

    /**
     * 数传文件解析配置
     */
    private String dataTransmissionParseConfig;


    /*====================自定义参数=========================*/

    /**
     * 卫星所属星座
     */
    @TableField(exist = false)
    private String constellation;

    /**
     * 卫星详情信息
     */
    @TableField(exist = false)
    private List<BSatellite> bSatelliteDetails;

    /**
     * 卫星参数列表
     */
    @TableField(exist = false)
    private List<BParam> paramList;

    /**
     * 卫星对应的参数
     */
    @TableField(exist = false)
    private String paramName;

    /**
     * 卫星运行时间
     */
    @TableField(exist = false)
    private String runTime;

    /**
     * 站点数目
     */
    @TableField(exist = false)
    private Long stationCount = 0L;

    /**
     * 机器人数目
     */
    @TableField(exist = false)
    private Long robotCount = 0L;

    /**
     * 卫星关联的地面站list
     */
    @TableField(exist = false)
    private List<Long> stationIdList;

    /**
     * 卫星配备的钉钉机器人list
     */
    @TableField(exist = false)
    private List<BDingTalkRobot> robotList;

    /**
     * 是否订阅该卫星参数报警
     */
    @TableField(exist = false)
    private Boolean isParamErrorAlarm;

    /**
     * 是否订阅该卫星出入境提醒
     */
    @TableField(exist = false)
    private Boolean isSatelliteInfoReminder;


    /**
     * 是否输出辅助文件
     */
    @TableField(exist = false)
    private Boolean outAssistData = false;

    /**
     * 卫星关联的机器人列表
     */
    @TableField(exist = false)
    private List<Long> robotIds;

    /**
     * 遥测解析配置Map
     */
    @TableField(exist = false)
    private Map<String, String> telemetryParseConfigMap;

    @SuppressWarnings(value = "unchecked")
    public void setTelemetryParseConfig(String telemetryParseConfig) {
        this.telemetryParseConfig = telemetryParseConfig;
        if(StrUtil.isNotEmpty(telemetryParseConfig)){
            this.telemetryParseConfigMap = (Map<String, String>) JacksonUtil.parseObject(telemetryParseConfig, Map.class);
        }
    }

    public Object getTelemetryParseConfig(String key, Class<?> clazz) {
        String value = this.telemetryParseConfigMap.get(key);
        if (ObjectUtil.isNull(value)) {
            throw new RuntimeException(String.format("卫星遥测解析配置未设置[%s]！", key));
        }

        if (clazz.equals(Integer.class)) {
            return Integer.parseInt(value);
        } else if (clazz.equals(Long.class)) {
            return Long.parseLong(value);
        } else if (clazz.equals(LocalDateTime.class)) {
            return DateUtil.toLocalDateTime(value);
        } else if (clazz.equals(Boolean.class)) {
            return Boolean.valueOf(value);
        }
        return value;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        BSatellite other = (BSatellite) obj;
        if (id == null) {
            return other.id == null;
        } else {
            return id.equals(other.id);
        }
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((id == null) ? 0 : id.hashCode());
        return result;
    }

}
