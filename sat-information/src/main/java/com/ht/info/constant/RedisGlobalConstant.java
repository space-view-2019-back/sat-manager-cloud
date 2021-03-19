package com.ht.info.constant;

/**
 * RedisConstant
 * 系统常量类
 */
public class RedisGlobalConstant {
	
	 //枚举d_enumerate表缓存KEY
	 public static String ALL_DENUMERATE_ETY_LIST_KEY = "ALL_DENUMERATE_ETY_LIST";
	 
	 //b_satellite表缓存KEY
	 public static String ALL_SATELLITE_OBJ_ID_KEY = "ALL_SATELLITE_OBJ_ID:%s";
//	 public static String ALL_SATELLITE_OBJ_EN_NAME_KEY = "ALL_SATELLITE_OBJ_EN_NAME:%s";
	 
	 //INFORMATION 服务启动锁
	 public static String  SAT_INFORMATION_SERVER_LOCK_KEY = "SAT_INFORMATION_SERVER_LOCK:%s";
	 
	 // BaseClient和BaseClientHandler
	 public static String  NETTY_CLIENT_DISABLE_LOG_FLAG_KEY = "NETTY_CLIENT_DISABLE_LOG_FLAG:%s";
	 /**
	     * 记录所有遥测参数的最新值
	  * key-satelliteId，value-Map<paraCode,BParam> 
	  */
	 public static String ALL_SATELLITE_PARAM_KEY = "ALL_SATELLITE_PARAM:%s";
	 
	//key-satelliteId，value- [key为遥测包的pkgFlag，value为对应包类型参数list<BParam>的Map 
	public static String ALL_SATELLITE_PKG_PARAM_KEY = "ALL_SATELLITE_PKG_PARAM:%s";
		 
	
	//钉钉机器人缓存信息 卫星--机器人级别
	public static String DING_TALK_ROBOT_KEY = "DING_TALK_ROBOT_%s:%s";
	
	//钉钉机器人发送消息数量
	public static String DING_TALK_ROBOT_MSG_COUNT_KEY = "DING_TALK_ROBOT_MSG_COUNT:%s";
	
	
	//以下为redis订阅频道,用于解决此项目在集群下websocket 能准确推送
	
	/**
	 * 群发自定义消息
	 */
	public static String REDIS_SEND_INFO_CHANNEL ="REDIS_SEND_INFO_CHANNEL";
	
	/**
	 * 群发遥测消息, 指定user_id
	 */
	public static String REDIS_SEND_NORMAI_INFO_CHANNEL ="REDIS_SEND_NORMAI_INFO_CHANNEL";
	
	/**
	 * 群发遥测消息
	 */
	public static String REDIS_SEND_PARAMS_TO_SAT_CHANNEL ="REDIS_SEND_PARAMS_TO_SAT_CHANNEL";
	
}
