package com.ht.cloud.constant;

/**
 * redis key规范 项目名简写:微服务名:表名:对应表中列名:对应表中列值 SMC:TELEMETRY:BPARAM:PARAMID:xxxx
 * 要求key全大写
 */
public class RedisGlobalConstant {

    /*
     * ===================== sat-telemetry模块Redis Keys========================================
     */
    /**
     * sat-telemetry微服务所用内容 key-satelliteId field-自定义 value-自定义
     * field-satelliteTime 实时遥测星时
     * field-delayedSatelliteTime 延时遥测星时
     * field-telemetryFrame 历史遥测帧数据
     */
    public static final String HASH_SMC_TELEMETRY_CACHE_SATELLITEID = "SMC:TELEMETRY:CACHE:SATELLITEID:%s";

    
    /**
     * 缓存b_telemetry_format表中的所有数据,field-satelliteId value-bTelemetryFormat对象Json
     */
    public static final String HASH_SMC_TELEMETRY_BTELEMETRYFORMAT = "SMC:TELEMETRY:BTELEMETRYFORMAT";

    /**
     * key-satelliteId field-pkgFlag value-bPkgJson
     */
    public static final String HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG = "SMC:TELEMETRY:BPACKAGE:SATELLITEID:%s";

    /**
     * key-satelliteId field-pkgCode(paramCode.substring(0,2)) value-bParamsJson
     */
    public static final String HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PKGCODE_BPARAMS = "SMC:TELEMETRY:BPARAM:SATELLITEID:%s";

    /**
     * key-satelliteId field-paraCode value-bParamJson
     */
    public static final String HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PARACODE_BPARAM = "SMC:TELEMETRY:BPARAM:SATELLITEID:%s";

    /**
     * key-satelliteId field-code value-bCurveJson
     */
    public static final String HASH_SMC_TELEMETRY_BCURVE_SATELLITEID_CODE_BCURVE = "SMC:TELEMETRY:BCURVE:SATELLITEID:%s";

    /**
     * key-satelliteId field-curveId value-bCurvePointsJson
     */
    public static final String HASH_SMC_TELEMETRY_BCURVEPOINT_SATELLITEID_CURVEID_BCURVEPOINTS = "SMC:TELEMETRY:BCURVEPOINT:SATELLITEID:%s";

    /**
     * key-satelliteId field-code value-bSpecJson
     */
    public static final String HASH_SMC_TELEMETRY_BSPEC_SATELLITEID_CODE_TEMPERATURE = "SMC:TELEMETRY:BSPEC:SATELLITEID:%s";

    /**
     * field-thermistorId value-BThermistor
     */
    public static final String HASH_SMC_TELEMETRY_BTHERMISTOR_ID_BTHERMISTOR = "SMC:TELEMETRY:BTHERMISTOR";

    /**
     * 缓存b_satellite表中的所有数据,field-satelliteId value-bSatellite对象Json
     */
    public static final String HASH_SMC_TELEMETRY_BSATELLITE = "SMC:TELEMETRY:BSATELLITE";

    /**
     * 缓存已解析过的遥测帧，key-satelliteID field-遥测帧 value-1
     */
    public static final String HASH_SMC_TELEMETRY_UNPACKED_FRAME = "SMC:TELEMETRY:CACHE:UNPACKED_FRAME:%s";
    
    /**
     * 去重所用遥测帧过期时间
     */
    public static final String STRING_SMC_TELEMETRY_FRAME_EXPIRE_TIME = "SMC:TELEMETRY:CACHE:FRAMEEXPIRETIME";
    /* ================== sat-information模块Redis Keys ======================= */
    public static final String HASH_SMC_INFORMATION_BSATELLITE_ID = "SMC:INFORMATION:BSATELLITE";
    /**
     * key-d_enumerate lable
     * <p>
     * value - d_enumerate
     */
    public static String HASH_SMC_INFORMATION_DENUMERATE_LABLE = "SMC:INFORMATION:DENUMERATE:LABLE:%S";

    /**
     * key-b_satellite id value - b_satellite
     */
    public static String HASH_SMC_COMMON_BSATELLITE = "SMC:COMMON:BSATELLITE";

    /**
     * key-b_satellite id value - b_satellite
     */
    public static String HASH_SMC_COMMON_STATION = "SMC:COMMON:STATION";

    /**
     * key1 satellite_id key2 para_code 每个卫星下参数代号对应的缓存信息
     */
    public static String HASH_SMC_INFORMATION_BPARAM_SATELLITE_ID_PARA_CODE = "SMC:INFORMATION:BPARAM:SATELLITEID:%s:PARACODE:%s";

    /**
     * key1 satellite_id key2 robot level 钉钉机器人缓存信息 卫星--机器人信息类型
     */
    public static String HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_MSG_TYPE = "SMC:INFORMATION:DINGTALKROBOT:SATELLITEID:%s:MSG_TYPE:%s";

    /**
     * 钉钉机器人TOKEN缓存信息 卫星ID
     */
    public static String STRING_SMC_INFORMATION_DING_TALK_ROBOT_ID_TOKEN = "SMC:INFORMATION:DINGTALKROBOT:TOKEN:%s";

    /**
     * key - Provider Id ,供应商接口格式配置
     */
    public static String HASH_SMC_INFORMATION_PROVIDER_CONFIG = "SMC:INFORMATION:PROVIDERCONFIG";


    /**
     * key satellite_id 据 satellite_id 获取对应的BInstructionFormat的对象
     */
    public static String HASH_SMC_INFORMATION_BINSTRUCTION_FORMAT_SATELLITE_ID = "SMC:INFORMATION:BINSTRUCTIONFORMAT:SATELLITEID:%s";

    /**
     * key BInstructionRule ID 据 id 获取对应的BInstructionRule的对象
     */
    public static String HASH_SMC_INFORMATION_BINSTRUCTION_RULE_ID = "SMC:INFORMATION:BINSTRUCTIONRULE:ID:%s";

    /**
     * key1 satellite_id key2 instruction_type 据 satellite_id和instruction_type
     * 获取对应的RSatelliteInstruction的对象
     */
    public static String HASH_SMC_INFORMATION_SRATELLITE_INSTRUCTION_SATELLITE_ID_TYPE = "SMC:INFORMATION:RSATELLITE_INSTRUCTION:SATELLITEID:%s:TYPE:%s";

    /**
     * key btle id 据 id 获取对应的tle的对象
     */
    public static String HASH_SMC_INFORMATION_BTLE_ID = "SMC:INFORMATION:BTLE:ID:%s";

    /**
     * key-server name INFORMATION 标示卫星是否正已经结束
     */
    public static String HASH_SMC_INFORMATION_TELEMETRY_END = "SMC:INFORMATION:TELEMETRY_END:%s";

    /**
     * key-server name INFORMATION 服务启动锁
     */
    public static String STRING_SMC_INFORMATION_SERVER_LOCK = "SMC:INFORMATION:SERVERLOCK:%s";

    /**
     * key-server name INFORMATION 服务日志标记
     */
    public static String STRING_SMC_INFORMATION_SERVER_LOG = "SMC:INFORMATION:SERVERLOG:%s";
    public static final String HASH_SMC_LOG_LOGS_TYPEINFO = "SMC:LOG:LOGS:TYPEINFO";

    /**
     * key - robot id 钉钉机器人发送消息数量记录
     */
    public static String STRING_SMC_INFORMATION_DING_TALK_ROBOT_MSG_COUNT = "SMC:INFORMATION:DINGTALKROBOT:MSGCOUNT:%s";

    /**
     * key-server name INFORMATION 卫星没有可读数据时的统计
     */
    public static String STRING_SMC_INFORMATION_SERVER_COUNT = "SMC:INFORMATION:SERVERCOUNT:%s";

    /**
     * key-server name INFORMATION 供应商下卫星接收遥测标记
     */
    public static String STRING_SMC_INFORMATION_RECEIVE_PROVIDER_SATELLITE = "SMC:INFORMATION:RECEIVE:PROVIDER%s:SATELLITE%s";

    /**
     * key-server name INFORMATION 卫星使用的地面站标识
     */
    public static String STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION = "SMC:INFORMATION:RECEIVE:STATION:SATELLITE:%s";

    /**
     * 卫星接收标识,放serviceID
     */
    public static String STRING_SMC_INFORMATION_RECEIVE_SATELLITE_MARK = "SMC:INFORMATION:RECEIVE:SATELLITE_MARK:%s";

    /**
     * key-server name INFORMATION 地面站标识接收时长
     */
    public static String HASH_SMC_INFORMATION_RECEIVE_STATION = "SMC:INFORMATION:RECEIVE:STATION:%s";


    /**
     * key-server name INFORMATION 卫星接受遥测帧开始时间
     */
    public static String HASH_SMC_INFORMATION_SERVER_TIME = "SMC:INFORMATION:SERVERTIME:%s";

    /**
     * SATELLITEID 卫星ID 存放当前卫星过境圈次
     */
    public static String STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN = "SMC:INFORMATION:SATELLITEID:%sTELEMETRYPLAN";

    /**
     * 标识供应商下的卫星过境，主要用于寰宇切换密钥时的判断
     */
    public static String STRING_SMC_INFORMATION_ING_PRO_ID_SAT_ID = "SMC:INFORMATION:ING::PRO_ID:%sSATID:%s";

    /**
     * 缓存测控中心应答状态
     */
    public static String STRING_SMC_INFORMATION_PROVIDER_ACK = "SMC:INFORMATION:PROVIDER_ACK:%s@%s";

    /**
     * key Provider enname  存放供应商的的包序号
     */
    public static String STRING_SMC_INFORMATION_PROVIDER_PACKAGE_SEQUENCE = "SMC:INFORMATION:PROVIDER:PACKAGESEQUENCE:%s";

    /**
     * key Provider ID
     */
    public static String HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID = "SMC:INFORMATION:LINKSTATUS:PROVIDER_ID:%s";

    /**
     * key Provider ID
     */
    public static String HASH_SMC_INFORMATION_SECRET_KEY_PROVIDER_ID = "SMC:INFORMATION:SECRET_KEY:PROVIDER_ID";

    /**
     * 遥测数据缓存KEY
     */
    public static String LIST_SMC_INFORMATION_TELEMETRY_DATA = "SMC:INFORMATION:TELEMETRY_DATA:%s";

    
    /**
     * 缓存订阅了某个参数的所有用户
     */
    public static final String HASH_SMC_HEALTHMONITOR_USERPARAM_PARAMID = "SMC:HEALTHMONITOR:USERPARAM:PARAMID";
    /*
     * ===================== sat-health-monitor模块Redis Keys========================================
     */
    /**
     * sat-health-monitor 微服务所用内容 paramId 参数ID 根据参数ID获取对应判读规则
     */
    public static final String HASH_SMC_HEALTHMONITOR_PARAMID = "SMC:HEALTHMONITOR:PARAMID:%s";
    /**
     * key satelliteId 根据satelliteId获取卫星所有的判读规则
     */
    public static final String HASH_SMC_HEALTHMONITOR_SATELLITEID = "SMC:HEALTHMONITOR:SATELLITEID:%s";
    public static final String HASH_SMC_HEALTHMONITOR_RULEDESC = "SMC:HEALTHMONITOR:RULEDESC:%s";
    /**
     * key paramId 获取paramValue
     */
    public static final String HASH_SMC_HEALTHMONITOR_PARAMVALUE = "SMS:HEALTHMONITOR:PARAMVALUE:%s";
    public static final String HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID = "SMC:HEALTHMONITOR:PARAMDATA:PARAMID";
    public static final String HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_DELAYED = "SMC:HEALTHMONITOR:PARAMDATA:PARAMID:DELAYED";
    public static final String HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK = "SMC:HEALTHMONITOR:PARAMDATA:PARAMID:RANGECHECK";
    public static final String HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID = "SMC:HEALTHMONITOR:PARAMRULE:PARAMID";
    public static final String HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID = "SMC:HEALTHMONITOR:PARAMRULE:RULEID";

    public static final String HASH_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE = "SMC:HEALTHMONITOR:TELEMETRY_SUBSCRIBE:%s";

    public static final String HASH_SMC_HEALTHMONITOR_PARAM_PARAMID = "SMC:HEALTHMONITOR:PARAM:PARAMID";
    /**
     * KEY SATELLITE_ID 获取paramdate
     */
    public static final String HASH_SMC_HEALTHMONITOR_PARAMFORMAT_SATELLITE_ID = "SMC:PARAMFORMAT:SATELLITE:D:%s";
    /**
     * key satelliteId 缓存所有的paramValue
     */
    public static final String HASH_SMC_HEALTHMONITOR_PARAMRULE_SATELLITEID = "SMC:HEALTHMONITOR:PARAMRULE:SATELLITEID:%s";

    /**
     * 缓存b_satellite表中的所有数据,field-satelliteId value-bSatellite对象Json
     */
    public static final String HASH_SMC_HEALTHMONITOR_BSATELLITE = "SMC:HEALTHMONITOR:BSATELLITE";

    /**
     * 缓存参数ID 对应的订阅用户信息
     */
    public static final String HASH_SMC_HEALTHMONITOR_USERPARAM_ID = "SMC:HEALTHMONITOR:USERPARAM:PARAMID";

    /**
     * 健康状态判读历史异常报错值
     * field-paramRuleId
     * value-报错paramData源码值
     */
    public static final String HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR = "SMC:HEALTHMONITOR:PARAMRULE:HISTORYERROR";
    
    /**
     * 缓存最新的星时，主要用于指令日志写入，及参数查询匹配
     * field-SATELLITE——ID
     * value-SATELLITE——TIME
     */
    public static final String HASH_SMC_HEALTHMONITOR_CACHE_SATELLITETIME = "SMC:HEALTHMONITOR:CACHE:SATELLITETIME";
    
    /*
     * ===================== sat-data-transmission模块Redis Keys ========================================
     */
    /**
     * sat-data-transmission微服务所用内容 key-satelliteId field-自定义 value-自定义
     */
    public static final String HASH_SMC_DATATRANSMISSION_CACHE_SATELLITEID = "SMC:DATATRANSMISSION:CACHE:%s";

    /**
     * field-satelliteId value-BDataTransmissionFrameConfigs
     */
    public static final String HASH_SMC_DATATRANSMISSION_BDATATRANSMISSIONFRAMECONFIG = "SMC:DATATRANSMISSION:BDATATRANSMISSIONFRAMECONFIG";
   
    /**
     * 分包队列redis
     */
    public static final String HASH_SMC_DATATRANSMISSION_QUEUE = "SMC:DATATRANSMISSION:QUEUE";
    
    /**
     * 初始化参数判读规则到缓存
     */
    public static final String HASH_SMC_HEALTHMONITOR_BPARAMRULEFORMAT = "SMC:BPARAMRULE";

    
    /* ======================sat-user======================= */
    /**
     * key userId 缓存用户信息
     */
    public static final String HASH_SMC_USER_USERINFO_ID = "SMC:USER:USERINFO:ID:%s";


    /**
     * key userID 缓存用户所拥有的菜单
     */
    public static final String HASH_SMC_USER_MENU = "SMC:USER:MENU:USERID";
    /**
     * key paramId 缓存用户订阅的参数信息
     */
    public static final String HASH_SMC_USER_USERPARAM = "SMC:USER:USERPARAM:USERID";
    public static final String HASH_SMC_USER_PACKAGE = "SMC:USER:PACKAGE:SATELLITEID";
    public static final String HASH_SMC_USER_USER = "SMC:USER:USER:USERID";
    /* =====================sat-satellite====================== */
    /**
     * key satellite 缓存所有的两行数
     */
    public static final String HASH_SMC_SATELLITE_TLE_SATELLITE = "SMC:SATELLITE:TLE:SATELLITEID:%s";

    /* ====================sat-instruction======================= */
    /**
     * SATELLITEID 卫星ID TYPE:1-前判 2-后判 3-公共前判 4-公共后判 ID: b_instruction
     * 获取对应的BInstructionRule的对象
     */
    public static String HASH_SMC_INSTRUCTION_INSTRUCTION_RULE_TYPE_ID = "SMC:INSTRUCTION:INSTRUCTIONRULE:SATELLITEID%s:TYPE:%s:ID:%s";

    /**
     * key : TELEMETRY_PLAN ID 圈次ID
     * 缓存当前过境圈次的指令队列信息 InstructionMessageVo
     */
    public static String HASH_SMC_INSTRUCTION_QUEUE_MESSAGE = "SMC:INSTRUCTION:QUEUEMESSAGE";

    /**
     * SATELLITEID 卫星ID 存放当前卫星过境圈次
     */
    public static String HASH_SMC_INSTRUCTION_SATELLITE_ID = "SMC:INSTRUCTION:SATELLITE:ID";

    /**
     * SATELLITEID 卫星ID 存放当前卫星过境圈次
     */
    public static String HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_SUSPEND = "SMC:INSTRUCTION:TELEMETRY_PLAN:SUSPEND";


    /**
     * field-instructionId,value-BInstruction的Map
     */
    public static String HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION = "SMC:INSTRUCTION:INSTRUCTIONID:BINSTRUCTION";
    /* ====================sat-task======================= */

    /**
     * SATELLITEID 卫星ID 存放当前卫星过境圈次
     */
    public static String HASH_SMC_TASK_STATION_PROVIDER = "SMC:TASK:STATION:PROVIDER";

    /**
     * 角色缓存
     */
    public static String HASH_SMC_TASK_ROLE = "SMC:TASK:ROLE";

    /* ====================sat-customized-23======================= */
    /**
     * 文件名缓存
     */
    public static String HASH_SMC_FTP_FILE_TIME = "SMC:CUSTOMIZED23:FTP_FILE_TIME";

    /**
     * 文件更新时间缓存
     */
    public static String HASH_SMC_FTP_FILE_TIME_CACHE = "SMC:CUSTOMIZED23:FTP_FILE_TIME_CACHE:%s";
    /**
     * 需上报给23所的异常日志
     */
    public static String LIST_SMC_ERROR_LOGS = "SMC:CUSTOMIZED23:ERROR_LOGS";

    /* ======================= sat-station ========================= */
    /**
     * 链路状态
     */
    public static String HASH_SMC_STATION_LINKSTATUS_PROVIDER_ID = "SMC:STATION:LINKSTATUS:PROVIDER:ID";

    /* ======================= sat-image-processor ========================= */
    /**
     * 文件处理状态
     */
    public static String STRING_SMC_IMAGE_PROCESSOR_FILE = "SMC:IMAGE_PROCESSOR:FILE_%s:%s";


    /* ======================= sat-migrate ========================= */
    /**
     * 同步入库到PG中的遥测参数
     */
    public static final String LIST_SMC_MIGRATE_PARAMDATA_TO_PG = "SMC:HEALTHMONITOR:PARAMDATA:TOPG";

    /**
     * 同步入库到TD中的遥测参数
     */
    public static final String LIST_SMC_MIGRATE_PARAMDATA_TO_TD = "SMC:HEALTHMONITOR:PARAMDATA:TOTD";



}
