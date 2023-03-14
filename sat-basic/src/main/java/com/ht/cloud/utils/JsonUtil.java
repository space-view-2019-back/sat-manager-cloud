package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;


@Slf4j
public class JsonUtil {

    public static String  getChangeJson(String beforeJson,String afterJson){
        JSONObject jsonObject = new JSONObject(),afterJsonObject = JSONObject.parseObject(afterJson),beforeJsonObject = JSONObject.parseObject(beforeJson);
        afterJsonObject.keySet().forEach(jsonKey->{
           Object afterObj = afterJsonObject.get(jsonKey);
           if(ObjectUtil.isNotNull(afterObj) && !afterObj.equals(beforeJsonObject.get(jsonKey))){
               jsonObject.put(jsonKey,afterObj);
           }
        });
        return jsonObject.toJSONString();
    }

}