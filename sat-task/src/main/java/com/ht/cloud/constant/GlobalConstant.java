package com.ht.cloud.constant;

/**
 * SystemConstant
 * 系统常量类
 */
public class GlobalConstant {
    /**
     * 运管角色ID【值班】
     */
    public static final Long MAINTAIN_ROLE_ID = 10L;
    
    /**
     * 领导角色ID【审批】
     */
    public static final Long LEADER_ROLE_ID = 11L;
    
    /* 卫星入境提前多久提示(min) */
    public static final Integer MIN_AHEAD_OF_SCHEDULE = 10;

    /* Quartz Delay Time(s) */
    public static final Integer QUARTZ_START_DELAY_TIME = 10;
}
