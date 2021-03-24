package com.ht.info.constant;

/**
 * RedisConstant  
 * 
 * redis key规范 项目名简写:表名:对应表中列名:对应表中列值
例如  SMC:BPARAM:PARAMID:xxxx 要求key全大写

 * 系统常量类
 */
public class RedisGlobalConstant {
	
	 //枚举d_enumerate表缓存KEY
	 public static String INFO_DENUMERATE_ALL = "INFO_DENUMERATE_ALL";
	 
	 //b_satellite表缓存KEY
	 public static String INFO_BSATELLITE_ID = "INFO:BSATELLITE:ID:%s";
	 
	 public static String INFO_BSATELLITE_EN_NAME = "INFO:BSATELLITE:EN_NAME:%s";
	 
	 //INFORMATION 服务启动锁
	 public static String  SAT_INFORMATION_SERVER_LOCK_KEY = "SAT_INFORMATION_SERVER_LOCK:%s";
	 
	 // BaseClient和BaseClientHandler服务日志标记
	 public static String  NETTY_CLIENT_DISABLE_LOG_FLAG_KEY = "NETTY_CLIENT_DISABLE_LOG_FLAG:%s";
	 
	 /**
	     * 记录所有遥测参数的最新值
	  * key-satelliteId，value-Map<paraCode,BParam> 
	  */
	 public static String ALL_SATELLITE_PARAM_KEY = "ALL_SATELLITE_PARAM:%s";
	 
	//key-satelliteId，value- [key为遥测包的pkgFlag，value为对应包类型参数list<BParam>的Map 
	public static String ALL_SATELLITE_PKG_PARAM_KEY = "ALL_SATELLITE_PKG_PARAM:%s";
		 
	//钉钉机器人缓存信息 卫星--机器人级别
	public static String INFO_DING_TALK_ROBOT_SATELLITE_ID_LEVEL = "INFO:DING_TALK_ROBOT:%s:%s";
	
	//钉钉机器人发送消息数量
	public static String INFO_DING_TALK_ROBOT_MSG_COUNT = "INFO:DING_TALK_ROBOT:MSG_COUNT:%s";
	
	//据 satellite_id 获取对应的BInstructionFormat的对象
	public static String INFO_BINSTRUCTION_FORMAT_SATELLITE_ID="INFO:BINSTRUCTION_FORMAT:SATELLITE_ID:%s";
	
	//据 id 获取对应的BInstructionRule的对象
	public static String INFO_BINSTRUCTION_RULE_ID="INFO:BINSTRUCTION_RULE:ID:%s";
	
	//据 satellite_id和instruction_type 获取对应的RSatelliteInstruction的对象
	public static String INFO_SRATELLITE_INSTRUCTION_SATELLITE_ID_TYPE="INFO:RSATELLITE_INSTRUCTION:%s:%s";
	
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
