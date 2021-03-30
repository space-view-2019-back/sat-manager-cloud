package com.ht.cloud.constant;

/**
 * RedisConstant  
 * 
 * redis key规范 项目名简写:表名:对应表中列名:对应表中列值
例如  SMC:BPARAM:PARAMID:xxxx 要求key全大写

 * 系统常量类
 */
public class RedisGlobalConstant {
	
	/**
	 *  key-d_enumerate lable
	 *  
	 *  value - d_enumerate
	 */
	 public static String HASH_SMC_INFORMATION_DENUMERATE_LABLE = "SMC:INFORMATION:DENUMERATE:LABLE:%S";
	 
	 /**
	  * key-b_satellite id
	  * value - b_satellite
	  */
	 public static String HASH_SMC_INFORMATION_BSATELLITE_ID = "SMC:INFORMATION:BSATELLITE:ID:%s";
	 
	 /**
	  * key-b_satellite en_name
	  * value - b_satellite
	  */
	 public static String HASH_SMC_INFORMATION_BSATELLITE_EN_NAME = "SMC:INFORMATION:BSATELLITE:ENNAME:%s";
	 
	 /**
	  * key1  satellite_id
	  * key2  para_code
	  * 每个卫星下参数代号对应的缓存信息
	  */
	public static String HASH_SMC_INFORMATION_BPARAM_SATELLITE_ID_PARA_CODE = "SMC:INFORMATION:BPARAM:SATELLITEID:%s:PARACODE:%s";
	 
	/**
	  * key1  satellite_id
	  * key2  robot level
	  * 钉钉机器人缓存信息 卫星--机器人级别
	  */
	public static String HASH_SMC_INFORMATION_DING_TALK_ROBOT_SATELLITE_ID_LEVEL = "SMC:INFORMATION:DINGTALKROBOT:SATELLITEID:%s:PARACODE:%s";
	
	 /**
	  * key-server name
	  * INFORMATION 服务启动锁
	  */
	 public static String  STRING_SMC_INFORMATION_SERVER_LOCK = "SMC:INFORMATION:SERVERLOCK:%s";
	 
	 /**
	  * key-server name
	  * INFORMATION 服务日志标记
	  */
	 public static String  STRING_SMC_INFORMATION_SERVER_LOG = "SMC:INFORMATION:SERVERLOG:%s";
	 
	/**
	 * key - robot id
	 * 钉钉机器人发送消息数量记录
	 */
	public static String STRING_SMC_INFORMATION_DING_TALK_ROBOT_MSG_COUNT = "SMC:INFORMATION:DINGTALKROBOT:MSGCOUNT:%s";
	
	/**
	 *  key  satellite_id
	 * 据 satellite_id 获取对应的BInstructionFormat的对象
	 */
	public static String HASH_SMC_INFORMATION_BINSTRUCTION_FORMAT_SATELLITE_ID="SMC:INFORMATION:BINSTRUCTIONFORMAT:SATELLITEID:%s";
	
	/**
	 * key  BInstructionRule ID
	 * 据 id 获取对应的BInstructionRule的对象
	 */
	public static String HASH_SMC_INFORMATION_BINSTRUCTION_RULE_ID="SMC:INFORMATION:BINSTRUCTIONRULE:ID:%s";
	
	/**
	 * key1  satellite_id
	 * key2  instruction_type
	 * 据 satellite_id和instruction_type 获取对应的RSatelliteInstruction的对象
	 */
	public static String HASH_SMC_INFORMATION_SRATELLITE_INSTRUCTION_SATELLITE_ID_TYPE="SMC:INFORMATION:RSATELLITE_INSTRUCTION:SATELLITEID:%s:TYPE:%s";
	
	/**
	 * key  btle id
	 * 据 id 获取对应的tle的对象
	 */
	public static String HASH_SMC_INFORMATION_BTLE_ID="SMC:INFORMATION:BTLE:ID:%s";
		
}
