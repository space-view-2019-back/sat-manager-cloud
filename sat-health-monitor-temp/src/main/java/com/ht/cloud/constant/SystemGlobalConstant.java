package com.ht.cloud.constant;

/**
 * SystemConstant
 * 系统常量类
 */
public class SystemGlobalConstant {
    /**
     * 最顶层 父菜单的menuId
     */
    public static final long TOP_MENU_ID = 0;

    /* 项目基目录  */
    public static final String BASE_PATH = "C:\\satmanager\\";

    /* 工程值类型 */
    public static final int PARA_VALUE_TYPE_UNSIGNED_INT = 1;     // 无符号整型
    public static final int PARA_VALUE_TYPE_SIGNED_INT = 2;       // 有符号整型
    public static final int PARA_VALUE_TYPE_FLOAT = 3;            // 浮点
    public static final int PARA_VALUE_TYPE_DOUBLE = 4;           // 双精度

    /* 源码值类型 */
    public static final int RAW_VALUE_TYPE_FLOAT = 65;            // 浮点
    public static final int RAW_VALUE_TYPE_DOUBLE = 66;           // 双精度
    public static final int RAW_VALUE_TYPE_UNSIGNED_INTEGER = 68; // 无符号整形
    public static final int RAW_VALUE_TYPE_SIGNED_INTEGER = 73;   // 有符号整形

    /* 处理方法类型 */
    public static final int PROC_ID_COMPLEMENT = 67;        // 补码
    public static final int PROC_ID_DOUBLE = 68;            // 双精度
    public static final int PROC_ID_CURVE = 69;             // 曲线
    public static final int PROC_ID_FLOAT = 70;             // 浮点
    public static final int PROC_ID_DESCRIPTION = 77;       // 描述
    public static final int PROC_ID_DIRECT_READ = 82;       // 直读
    public static final int PROC_ID_TEMPERATURE = 84;       // 温度
    public static final int PROC_ID_OTHER_HANDLER = 87;     // 外挂处理
    public static final int PROC_ID_COMPLEMENT_CURVE = 88;  // 补码曲线

    /* DingTalk */
    public static final String DING_TALK_MESSAGE_TITLE_SUSAT1 = "苏丹一号";
    public static final String DING_TALK_MESSAGE_TITLE_BNU1 = "京师一号";
    public static final String DING_TALK_MESSAGE_TITLE_DES1 = "鸿雁一号";
    public static final String DING_TALK_MESSAGE_TITLE_KT1A = "开拓一号";

    public static final Integer PLAN_END_JUDGEMENT_TIME = 10;

    /* 卫星入境提前多久提示(min) */
    public static final Integer MIN_AHEAD_OF_SCHEDULE = 10;

    /* Quartz Delay Time(s) */
    public static final Integer QUARTZ_START_DELAY_TIME = 10;

    /* session中存放用户信息的key值 */
    public static final String SESSION_USER_INFO = "userInfo";
    public static final String SESSION_USER_PERMISSION = "userPermission";

    /*  前端url用于解决跨域问题 */
    public static String[] FRONT_END_URLS = {
            "http://127.0.0.1:8066" // 轨道显示页面
            , "http://127.0.0.1:8097" // 运管系统
            , "http://139.9.206.20:8066"
            , "http://139.9.206.20:8097"
            , "http://139.9.84.133:8066"
            , "http://139.9.84.133:8097"
            , "http://satmanager.qxsjcloud.com"
            , "http://tracker.qxsjcloud.com:53828"
    };

    /* 登录页URL */
    // public static String BASE_URL = "http://satmanager.qxsjcloud.com";

    /*  139.9.206.20服务器  */
    // public static String BASE_URL = "http://139.9.206.20:8090";
    // public static String LOGIN_PAGE_URL = "http://tracker.qxsjcloud.com:53828/#/telemetryDisplay/1/";

    /* 139.9.84.133服务器 */
    public static String BASE_URL = "http://139.9.84.133:8090";
    public static String LOGIN_PAGE_URL = "http://satmanager.qxsjcloud.com/#/telemetryDisplay/1/";
    
    public static final String INSERT_INTO = "insert into ";
    
    public static final String UTF_8 = "UTC-8"; 
}
