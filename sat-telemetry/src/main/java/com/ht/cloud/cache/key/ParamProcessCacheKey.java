package com.ht.cloud.cache.key;

import java.util.Arrays;
import java.util.Objects;

/**
 * @program: sat-manager-cloud
 * @description: 参数解析结果组合key
 * @author: JiachengLai
 * @create: 2023-10-22
 **/
public record ParamProcessCacheKey(Long paramId, byte[] bytes) {
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;  // 自身对比
        if (o == null || getClass() != o.getClass()) return false;  // 类型和空值检查
        ParamProcessCacheKey that = (ParamProcessCacheKey) o;
        return Objects.equals(paramId, that.paramId) &&  // Long类型比较
                Arrays.equals(bytes, that.bytes);  // byte数组比较
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(paramId);  // Long类型的哈希码
        result = 31 * result + Arrays.hashCode(bytes);  // byte数组的哈希码，然后与之前的结果组合
        return result;
    }
}
