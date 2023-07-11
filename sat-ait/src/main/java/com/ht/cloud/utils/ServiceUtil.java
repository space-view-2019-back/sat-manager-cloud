package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.creator.DefaultDataSourceCreator;
import com.baomidou.dynamic.datasource.spring.boot.autoconfigure.DataSourceProperty;
import com.ht.cloud.bo.AitDataSourceProperty;
import com.ht.cloud.bo.RequestSelectData;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.service.IRedisService;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.sql.DataSource;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Slf4j
@Getter
@Component
public class ServiceUtil {

    public static final ThreadLocal<String> threadLocal = ThreadLocal.withInitial(()->"");

    public static final ConcurrentHashMap<String,AitDataSourceProperty> dataSourceMap = new ConcurrentHashMap<>();

    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil instance;

    @Autowired
    private DynamicRoutingDataSource dynamicRoutingDataSource;

    @Autowired
    private DefaultDataSourceCreator dataSourceCreator;

    @Autowired
    public IRedisService redisService;

    public String tempPath = "";


    /**
     * 参数映射关系
     */
    private Map<String, BParam> paramMap = new HashMap<>();

    private Map<String,String> cmdDescMap = new HashMap<>();

    private Map<String,String> pkgDescMap = new HashMap<>();

    private Map<String,String> satDescMap = new HashMap<>();

    private Map<String,RequestSelectData> md5CacheMap = new HashMap<>();


    /* 定时脚本线程池 */
    private  ScheduledExecutorService scheduledExecutorService = Executors.newScheduledThreadPool(2);

    @PostConstruct
    public void init() {
        instance = this;
        initTempPath();
    }

    private void initTempPath() {
        try {
            File tempFile = File.createTempFile("test", ".dat");
            tempPath= tempFile.getParent()+File.separator;
            tempFile.deleteOnExit();
        }catch (Exception e) {
            log.error(e.getMessage(),e);
        }
    }

    public void addDataBases(AitDataSourceProperty aitDataSourceProperty){
        AitDataSourceProperty cacheDataSource =  dataSourceMap.get(aitDataSourceProperty.getLockKey());
        if(ObjectUtil.isNull(cacheDataSource) || ObjectUtil.notEqual(cacheDataSource,aitDataSourceProperty)){
            DataSourceProperty dataSourceProperty = new DataSourceProperty();
            BeanUtils.copyProperties(aitDataSourceProperty, dataSourceProperty);
            DataSource dataSource = dataSourceCreator.createDataSource(dataSourceProperty);
            dynamicRoutingDataSource.addDataSource(aitDataSourceProperty.getLockKey(), dataSource);
            dataSourceMap.put(aitDataSourceProperty.getLockKey(),aitDataSourceProperty);
        }
    }

    public String putMd5Cache(RequestSelectData data){
        String md5Key = DigestUtil.md5Hex(JacksonUtil.toJsonString(data));
        md5CacheMap.put( md5Key,data);
        return md5Key;
    }

    public boolean isSatData(String md5Key){
        RequestSelectData data = md5CacheMap.get(md5Key);
        return ObjectUtil.isNotEmpty(data) && RequestSelectType.SAT.equals(data.getType());
    }

    public boolean isNormalData(String md5Key){
        RequestSelectData data = md5CacheMap.get(md5Key);
        return ObjectUtil.isNotEmpty(data);
    }
}
