package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ht.cloud.factory.ObjectMapperSingleton;

import java.util.List;
import java.util.Map;
import java.util.Set;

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

    public static <T> T parseObject(String json, Class<T> clazz) {
        if (StrUtil.isEmpty(json)) {
            return null;
        }
        try {
            return ObjectMapperSingleton.getInstance().readValue(json, clazz);
        } catch (JsonProcessingException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static <T> T parseObject(Object json, Class<T> clazz) {
        if (ObjectUtil.isNull(json)) {
            return null;
        }
        return parseObject(json.toString(), clazz);
    }

    public static <T> T parseObject(String json, TypeReference<T> valueTypeRef) {
        try {
            return ObjectMapperSingleton.getInstance().readValue(json, valueTypeRef);
        } catch (JsonProcessingException e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * json 转 List<T>
     */
    public static <T> List<T> jsonToList(Object json, Class<T> clazz) {
        if (ObjectUtil.isNull(json)) {
            return null;
        }
        return jsonToList(json.toString(), clazz);
    }

    /**
     * json 转 Set<T>
     */
    public static <T> Set<T> jsonToSet(String json, Class<T> clazz) {
        Set<T> set = null;
        ObjectMapper mapper = ObjectMapperSingleton.getInstance();
        try {
            JavaType t = mapper.getTypeFactory().constructParametricType(Set.class, clazz);
            set = mapper.readValue(json, t);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return set;
    }

    /**
     * json 转 List<T>
     */
    public static <T> List<T> jsonToList(String json, Class<T> clazz) {
        List<T> list = null;
        ObjectMapper mapper = ObjectMapperSingleton.getInstance();
        try {
            JavaType t = mapper.getTypeFactory().constructParametricType(List.class, clazz);
            list = mapper.readValue(json, t);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    /**
     * json 转 Map<K, V>
     */
    public static <K, V> Map<K, V> jsonToMap(String json, Class<K> keyClazz, Class<V> valueClazz) {
        Map<K, V> map = null;
        ObjectMapper mapper = ObjectMapperSingleton.getInstance();
        try {
            JavaType t = mapper.getTypeFactory().constructParametricType(Map.class, keyClazz, valueClazz);
            map = mapper.readValue(json, t);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return map;
    }
}
