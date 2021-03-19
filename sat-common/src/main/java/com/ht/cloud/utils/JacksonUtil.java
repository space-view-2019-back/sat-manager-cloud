package com.ht.cloud.utils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.factory.ObjectMapperSingleton;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-10-22
 **/

public class JacksonUtil {
    public static String toJsonString(Object o) {
        String json = "";
        try {
            json = ObjectMapperSingleton.getInstance().writeValueAsString(o);
        } catch (JsonProcessingException e) {
            e.printStackTrace();
        }
        return json;
    }

    public static <T> T parseObject(String Json, Class<T> clazz) {
        try {
            return ObjectMapperSingleton.getInstance().readValue(Json, clazz);
        } catch (JsonProcessingException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static <T> T parseObject(String Json, TypeReference<T> valueTypeRef) {
        try {
            return ObjectMapperSingleton.getInstance().readValue(Json, valueTypeRef);
        } catch (JsonProcessingException e) {
            e.printStackTrace();
        }
        return null;
    }
}
