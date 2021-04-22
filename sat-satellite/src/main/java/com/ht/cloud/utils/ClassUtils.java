package com.ht.cloud.utils;

import com.alibaba.fastjson.JSON;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;


public class ClassUtils{
	
	@SuppressWarnings("unchecked")
	public static Object newInstructionInstance(String classType,String frameConfig,String initVal) throws Exception{
		String classPath =String.format("com.ht.info.vo.instruction.%sInjectionInstructionFrame",classType);
        // 根据给定的类名初始化类
        Object obj = Class.forName(classPath).newInstance();
        Map<String, Object> objMap = JSON.parseObject(frameConfig, Map.class);
        // 循环查找想要的字段
        for (String fieldName : objMap.keySet()) {
        	  Field field = obj.getClass().getDeclaredField(fieldName);
        	  field.setAccessible(true);
        	  field.set(obj, objMap.get(fieldName).toString());
        }
        invoke(obj, "init", initVal);
		return obj;
	}
	
	public static void invoke(Object obj ,String methodName,Object args) throws Exception{
		Method method = obj.getClass().getDeclaredMethod(methodName,args.getClass());
        method.invoke(obj,args);
	}
	
}
