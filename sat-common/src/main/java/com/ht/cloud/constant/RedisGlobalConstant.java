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
     * 自定义遥测参数缓存
     * field-satelliteId value-customizedParams
     */
    public static final String HASH_SMC_TELEMETRY_CUSTOMIZEDPARAMS = "SMC:TELEMETRY:CUSTOMIZED_PARAMS";

    /**
     * 自定义遥测包缓存
     * field-satelliteId value-customizedParams
     */
    public static final String HASH_SMC_TELEMETRY_CUSTOMIZEDPACKAGE = "SMC:TELEMETRY:CUSTOMIZED_PACKAGE";

    /**
     * 圈次遥测帧缓存
     * %s为圈次id
     */
    public static final String LIST_SMC_TELEMETRY_PLAN_FRAMEDATA = "SMC:TELEMETRY:PLAN:FRAMEDATA:%s";

    /**
     * 圈次初始化星时
     * key-圈次id
     * value-圈次初始化星时
     */
    public static final String HASH_SMC_TELEMETRY_PLAN_INITSATTIME = "SMC:TELEMETRY:PLAN:INITSATTIME";

    /**
     * 离指定时间最近的两行数
     * key-指定时间
     * value-TLE
     */
    public static final String HASH_SMC_TELEMETRY_TLE_CACHE = "SMC:TELEMETRY:TLE:CACHE";

    /**
     * 近期解析遥测包星时
     * %s-pkgId
     * key-包星时
     * value-星时重复计数
     */
    public static final String HASH_SMC_TELEMETRY_PKG_SATTIME = "SMC:TELEMETRY:PKG:INITSATTIME:%s";


    public static String STRING_SMC_SATELLITE_UP_STATUS = "SMC:SATELLITE:UP_STATUS:%s";



    /* ================== sat-information模块Redis Keys ======================= */

    /**
     * key-d_enumerate lable
     * value - d_enumerate
     */
    public static String HASH_SMC_INFORMATION_DENUMERATE_LABLE = "SMC:INFORMATION:DENUMERATE:LABLE:%S";


    /**
     * key-d_enumerate lable
     * value - d_enumerate
     */
    public static String HASH_SMC_INFORMATION_RECEIVE_TELEMETRY = "SMC:INFORMATION:RECEIVE_TELEMETRY";

    /**
     * key-b_satellite id value - b_satellite
     */
    public static String HASH_SMC_COMMON_BSATELLITE = "SMC:COMMON:BSATELLITE";

    /**
     * FTP扫描表级锁 key ftp——id
     */
    public static final String STRING_SMC_COMMON_SCAN_FTP_LOCK = "SMC:COMMON:SCAN_FTP:LOCK:%s";

    /**
     * FTP扫描文件锁 key fileName
     */
    public static final String STRING_SMC_COMMON_FTP_FILE_LOCK = "SMC:COMMON:FTP_FILE:LOCK:%s";

    /**
     * key-b_satellite id value - b_satellite
     */
    public static String HASH_SMC_COMMON_STATION = "SMC:COMMON:STATION";

    /**
     * 天气缓存
     */
    public static String STRING_SMC_COMMON_WEATHER_INFO = "SMC:COMMON:WEATHER_INFO";

    /**
     * key1 satellite_id key2 robot level 钉钉机器人缓存信息 卫星--机器人信息类型
     */
    public static String HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_MSG_TYPE = "SMC:INFORMATION:DINGTALKROBOT:SATELLITEID:%s:MSG_TYPE:%s";

    /**
     * 钉钉机器人TOKEN缓存信息 卫星ID
     */
    public static String STRING_SMC_INFORMATION_DING_TALK_ROBOT_ID_TOKEN = "SMC:INFORMATION:DINGTALKROBOT:TOKEN:%s";


    /**
     * key-server name INFORMATION 标示卫星实时数传是否正已经结束
     */
    public static String HASH_SMC_INFORMATION_DATA_TRANS_END = "SMC:INFORMATION:DATA_TRANS_END:%s";

    /**
     * key-server name INFORMATION 服务启动锁
     */
    public static String STRING_SMC_INFORMATION_SERVER_LOCK = "SMC:INFORMATION:SERVERLOCK:%s";

    /**
     * key-server name INFORMATION 服务日志标记
     */
    public static String STRING_SMC_INFORMATION_SERVER_LOG = "SMC:INFORMATION:SERVERLOG:%s";

    /**
     * key - robot id 钉钉机器人发送消息数量记录
     */
    public static String STRING_SMC_INFORMATION_DING_TALK_ROBOT_MSG_COUNT = "SMC:INFORMATION:DINGTALKROBOT:MSGCOUNT:%s";

    /**
     * key-server name INFORMATION 卫星没有可读数据时的统计  卫星英文名
     */
    public static String STRING_SMC_INFORMATION_SERVER_COUNT_TELEMETRY = "SMC:INFORMATION:SERVER_COUNT:TELEMETRY:%s";

    /**
     * key-server name INFORMATION 实时数传没有可读数据时的统计  卫星英文名
     */
    public static String STRING_SMC_INFORMATION_SERVER_COUNT_DATAT_RANS = "SMC:INFORMATION:SERVER_COUNT:DATAT_RANS:%s";


    /**
     * key-server name INFORMATION 供应商下卫星接收遥测标记
     */
    public static String STRING_SMC_INFORMATION_RECEIVE_DATA_PROVIDER_SATELLITE = "SMC:INFORMATION:RECEIVE_DATA:PROVIDER_%s:SATELLITE_%s:%s";

    /**
     * key-server name INFORMATION 23所实时数传缓存圈次KEY
     */
    public static String STRING_SMC_INFORMATION_23DATA_TRANS_NOTIFY = "SMC:INFORMATION:23DATA_TRANS:NOTIFY:%s";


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
    public static String HASH_SMC_INFORMATION_SERVER_TIME_TELEMETRY = "SMC:INFORMATION:SERVERTIME:TELEMETRY:%s";

    /**
     * key-server name INFORMATION 卫星接受遥测帧开始时间
     */
    public static String HASH_SMC_INFORMATION_SERVER_TIME_DATA_TRANS = "SMC:INFORMATION:SERVERTIME:DATA_TRANS:%s";

    /**
     * SATELLITEID 卫星ID 存放当前卫星过境圈次
     */
    public static String STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN = "SMC:INFORMATION:SATELLITE:TELEMETRY_PLAN:%s";

    /**
     * SATELLITEID 卫星ID 存放当前卫星过境数传圈次
     */
    public static String HASH_SMC_INFORMATION_SATELLITE_DATA_TRANS = "SMC:INFORMATION:SATELLITE:DATA_TRANS";


    /**
     * 标识供应商下的卫星过境，主要用于寰宇切换密钥时的判断
     */
    public static String STRING_SMC_INFORMATION_RECEIVE_ING_PRO_ID_SAT_ID = "SMC:INFORMATION:RECEIVE_ING:%s_%s";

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
    public static String LIST_SMC_INFORMATION_TELEMETRY_DATA = "SMC:INFORMATION:TELEMETRY_DATA:%s:%s";

    /**
     * 实时数传数据缓存KEY
     */
    public static String LIST_SMC_INFORMATION_TRANS_DATA = "SMC:INFORMATION:TRANS_DATA:%s";

    /* ===================== sat-health-monitor模块Redis Keys======================================== */
    /**
     * 实时遥测参数数据缓存（原有Redis数据）
     */
    public static final String HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_PRE = "SMC:HEALTHMONITOR:PARAMDATA:PARAMID:PRE";

    /**
     * 圈次错误标识
     */
    public static final String HASH_SMC_HEALTHMONITOR_TELEMETRY_PLAN_ERROR = "SMC:HEALTHMONITOR:TELEMETRY_PLAN_ERROR:%s";

    /**
     * 实时遥测参数数据缓存（新进数据）
     */
    public static final String HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID = "SMC:HEALTHMONITOR:PARAMDATA:PARAMID";

    public static final String HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_DELAYED = "SMC:HEALTHMONITOR:PARAMDATA:PARAMID:DELAYED";

    public static final String HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK = "SMC:HEALTHMONITOR:PARAMDATA:PARAMID:RANGECHECK";

    public static final String HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID = "SMC:HEALTHMONITOR:PARAMRULE:PARAMID";

    public static final String HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID = "SMC:HEALTHMONITOR:PARAMRULE:RULEID";

    public static final String HASH_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE = "SMC:HEALTHMONITOR:TELEMETRY_SUBSCRIBE:%s";

    public static final String HASH_SMC_HEALTHMONITOR_PARAM_PARAMID = "SMC:HEALTHMONITOR:PARAM:PARAMID";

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
     * 参数ID与订阅规则id的关联
     * value-subscribeIds
     */
    public static final String SET_SMC_HEALTHMONITOR_CHECKPARAM_SUBSCRIBEID = "SMC:HEALTHMONITOR:CHECKPARAM:SUBSCRIBEID:%s";

    /**
     * 订阅id与判读订阅之间的关联
     * field-subscribeId value-CheckSubscribe
     */
    public static final String HASH_SMC_HEALTHMONITOR_CHECKSUBSCRIBE_SUBSCRIBEID = "SMC:HEALTHMONITOR:CHECKSUBSCRIBE:SUBSCRIBEID";

    /* ===================== sat-data-transmission模块Redis Keys ======================================== */
    /**
     * field-satelliteId value-BDataTransmissionFrameConfigs
     */
    public static final String HASH_SMC_DATATRANSMISSION_BDATATRANSMISSIONFRAMECONFIG = "SMC:DATATRANSMISSION:BDATATRANSMISSIONFRAMECONFIG";

    /**
     * 分包队列redis
     */
    public static final String HASH_SMC_DATATRANSMISSION_QUEUE = "SMC:DATATRANSMISSION:QUEUE";

    public static final String HASH_SMC_2CUSTOMIZED23_DATA_PKG_QUEUE = "SMC:CUSTOMIZED23:DATA_PKG_QUEUE";

    /* ======================sat-user======================= */
    /**
     * key paramId 缓存用户订阅的参数信息
     */
    public static final String HASH_SMC_USER_USERPARAM = "SMC:USER:USERPARAM:USERID";

    public static final String HASH_SMC_USER_USER = "SMC:USER:USER:USERID";

    /**
     * 用户登录 包缓存信息
     */
    public static final String HASH_SMC_USER_SATELLITE_CACHE = "SMC:USER:USER:SATELLITE_CACHE:%s:%s";

    public static final String STRING_SMC_USER_DINGDING_TOKEN = "SMC:USER:DINGDING_TOKEN";

    public static final String STRING_SMC_USER_MOBILE_LOGIN = "SMC:USER:MOBILE_LOGIN:%s";
    public static final String STRING_SMC_USER_MOBILE_LOCK = "SMC:USER:MOBILE_LOCK:%s";


    /* ====================sat-instruction======================= */
    /**
     * SATELLITEID 卫星ID TYPE:1-前判 2-后判 3-公共前判 4-公共后判 ID: b_instruction
     * 获取对应的BInstructionRule的对象
     */
    public static String HASH_SMC_INSTRUCTION_INSTRUCTION_RULE_TYPE_ID = "SMC:INSTRUCTION:INSTRUCTIONRULE:SATELLITEID%s:TYPE:%s:ID:%s";


    /**
     * SATELLITEID 卫星ID 存放当前卫星过境圈次
     */
//    public static String HASH_SMC_INSTRUCTION_SATELLITE_ID = "SMC:INSTRUCTION:SATELLITE:ID";

    /**
     * SATELLITEID 卫星ID 存放当前卫星过境圈次
     */
    public static String HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_SUSPEND = "SMC:INSTRUCTION:TELEMETRY_PLAN:SUSPEND";


    /**
     * field-instructionId,value-BInstruction的Map
     */
    public static String HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION = "SMC:INSTRUCTION:INSTRUCTIONID:BINSTRUCTION";


    /**
     * key:code  val:遥测参数
     * 指令规则对应的表达式
     */
    public static String HASH_SMC_INSTRUCTION_PARAM = "SMC:INSTRUCTION:PARAM";

    /* ====================sat-task======================= */

    /**
     * SATELLITEID 卫星ID 存放当前卫星过境圈次
     */
    public static String HASH_SMC_TASK_STATION_PROVIDER = "SMC:TASK:STATION:PROVIDER";

    /* ====================sat-customized-23======================= */
    /**
     * 文件名缓存
     */
    public static String STRING_SMC_FTP_FILE_TIME = "SMC:CUSTOMIZED23:FTP_FILE_TIME:%S";

    /**
     * 文件更新时间缓存
     */
    public static String HASH_SMC_FTP_FILE_TIME_CACHE = "SMC:CUSTOMIZED23:FTP_FILE_TIME_CACHE:%s";
    /**
     * 需上报给23所的异常日志
     */
    public static String LIST_SMC_ERROR_LOGS = "SMC:CUSTOMIZED23:ERROR_LOGS";

    /* ======================= sat-image-processor ========================= */
    /**
     * 文件处理状态
     */
    public static String STRING_SMC_IMAGE_PROCESSOR_FILE = "SMC:IMAGE_PROCESSOR:FILE_%s:%s";

    /* ======================= sat-migrate ========================= */
    /**
     * 同步入库到PG中的遥测参数
     */
    public static final String LIST_SMC_MIGRATE_POSTGRE_PARAMDATA = "SMC:MIGRATE:POSTGRE:PARAMDATA";

    /**
     * 同步入库到TD中的遥测帧数据
     */
    public static final String LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA = "SMC:MIGRATE:TDENGINE:FRAMEDATA";

    /**
     * 同步入库到TD中的遥测包数据
     */
    public static final String LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA = "SMC:MIGRATE:TDENGINE:PACKAGEDATA";

    /**
     * 同步入库到PG中的遥测包数据
     */
    public static final String LIST_SMC_MIGRATE_POSTGRE_PACKAGEDATA = "SMC:MIGRATE:POSTGRE:PACKAGEDATA";

    /**
     * 同步入库到TD中的遥测参数
     */
    public static final String LIST_SMC_MIGRATE_TDENGINE_PARAMDATA = "SMC:MIGRATE:TDENGINE:PARAMDATA";

    /*
     * ===================== sat-AIT模块Redis Keys========================================
     */

    /**
     * 卫星缓存
     */
    public static final String STRING_SMC_AIT_SATELLITE = "SMC:AIT:SATELLITE";

    /**
     * 包缓存
     */
    public static final String STRING_SMC_AIT_PACKAGE = "SMC:AIT:PACKAGE";

    /**
     * 包缓存
     */
    public static final String STRING_SMC_AIT_GROUP_PACKAGE = "SMC:AIT:GROUP_PACKAGE";

    /**
     * 指令缓存
     */
    public static final String STRING_SMC_AIT_COMMAND = "SMC:AIT:COMMAND:%s";

    /**
     * 参数缓存
     */
    public static final String STRING_SMC_AIT_PARAM = "SMC:AIT:PARAM";


    /**
     * 数据存储
     */
    public static final String STRING_AIT_DATA_STORAGE = "SMC:AIT:DATA_STORAGE";

    /**
     * 消息接收
     */
    public static final String STRING_AIT_MESSAGE_RECEIVE = "SMC:AIT:MESSAGE_RECEIVE";

    /**
     * 消息发送
     */
    public static final String STRING_AIT_MESSAGE_SEND = "SMC:AIT:MESSAGE_SEND";


    /*
     * ===================== sat-basic模块Redis Keys========================================
     */

    public static String STRING_SMC_BASIC_PARAM_REPORT = "SMC:ASIC:PARAM_REPORT:%s";




}
