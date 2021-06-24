package com.ht.cloud.constant;

/**
 * SystemConstant
 * 系统常量类
 */
public class GlobalConstant {
    /**
     * 运管人员【值班】
     */
    public static final String MAINTAIN_ROLE_NAME = "运管人员";
    
    /**
     * 值班审批人员【审批】
     */
    public static final String LEADER_ROLE_NAME = "值班审批人员";
    
    /* 卫星入境提前多久提示(min) */
    public static final Integer MIN_AHEAD_OF_SCHEDULE = 10;

    /* Quartz Delay Time(s) */
    public static final Integer QUARTZ_START_DELAY_TIME = 10;
}
