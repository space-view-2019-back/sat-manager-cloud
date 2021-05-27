package com.ht.cloud.utils;

/**
 * 
 * @author WangHuan
 * @date 2021年4月28日
 */
public class StringUtil extends org.apache.commons.lang3.StringUtils {
	
	public final  static String BRACKETS_FORMAT ="(%s)";
	public final  static String BRACKETS_CHANGE_FORMAT ="(%s->%s)";
	public final  static String SUB_STR ="-";
	public final  static String ADD_STR ="+";
	
	public final  static String BEFOR_JUDGE ="beforJudge";
	public final  static String AFTER_JUDGE ="afterJudge";
	public final  static String SEND_STATION ="sendStation";
	
	
    /**
     * 
     * 
     * @param paraName 参数名
     * @param procDesc 处理描述
     * @param ruleDesc 规则描述
     * @return 返回  procDesc 和 ruleDesc 规则相对应的参数名描述
     * eg: parseProcDesc("B4：电机开关状态", "0-电机关|1-电机开", "(0)")
     * 返回B4：电机开关状态(电机关)
     * 
     */
    public static String parseProcDesc(String paraName,String procDesc,String ruleDesc) {
    	if(isEmpty(procDesc)) {
    		return paraName+ruleDesc;
    	}
    	//取第一个字符串
    	String checkStr = ruleDesc.substring(1,ruleDesc.length()-1).split(",")[0];
    	for (String desc : procDesc.split("\\|")) {
    		String checkDesc = (checkStr+SUB_STR);
    		if(desc.contains(checkDesc)) {
    			return paraName+ String.format(BRACKETS_FORMAT,desc.substring(checkDesc.length()));
    		}
		}
    	return paraName;
	}
   
}
