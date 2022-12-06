package com.ht.cloud.constant;

public class SystemGlobalConstant {
    /**
     * 系统标签
     */
    public static final String SYSTEM_TAG = "SatManager";

    /**
     * 最顶层 父菜单的menuId
     */
    public static final Long TOP_MENU_ID = 0L;

    public static final String COMMA = ",";

    public static final String COMMA_FMT = ",%s,";

    /* 卫星入境提前多久提示(min) */
    public static final Integer MIN_AHEAD_OF_SCHEDULE = 10;

    /* Quartz Delay Time(s) */
    public static final Integer QUARTZ_START_DELAY_TIME = 10;

    public static final String SELECT_PARAM_ID_FMT = "P_%s_%s_%s";

    public static final String SELECT_RESOURCE_ID_FMT = "P_%s_%s";

    public static final String SELECT_ID_START = "P";

    public static final String SAT = "SAT";

    public static final String LAST_ONE = "limit 1 offset 0";

    public final static String BEFORE_JUDGE = "beforeJudge";
    public final static String AFTER_JUDGE = "afterJudge";
    public final static String SEND_STATION = "sendStation";

    public static final String EMPTY = "";

}
