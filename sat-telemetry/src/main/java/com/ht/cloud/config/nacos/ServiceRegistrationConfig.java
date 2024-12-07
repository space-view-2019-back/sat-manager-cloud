package com.ht.cloud.config.nacos;

import com.alibaba.cloud.nacos.NacosDiscoveryProperties;
import com.alibaba.cloud.nacos.registry.NacosServiceRegistry;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.consumer.FrameDataMsgConsumer;
import com.ht.cloud.consumer.persistence.postgresql.PGFrameDataConsumer;
import com.ht.cloud.consumer.persistence.postgresql.PGPackageDataConsumer;
import com.ht.cloud.consumer.persistence.tdengine.TDFrameDataConsumer;
import com.ht.cloud.consumer.persistence.tdengine.TDPackageDataConsumer;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.ThreadUtil;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.serviceregistry.Registration;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @program: sat-manager-cloud-dev
 * @description: 服务角色动态决定类。
 * 该类通过监测 Nacos 注册中心的服务实例情况，动态决定当前服务的角色（Provider 或 Consumer）。
 * 根据服务角色的变化，自动注册和注销服务。
 * @author: JiachengLai
 * @create: 2024-11-26
 **/
@Component
@Slf4j
@Configuration
public class ServiceRegistrationConfig {

    /**
     * 当前应用的名称
     */
    @Value("${spring.application.name}")
    private String applicationName;

    /**
     * Nacos 服务发现的属性配置
     */
    @Autowired
    private NacosDiscoveryProperties nacosDiscoveryProperties;

    /**
     * Nacos 服务注册中心实例，用于服务的注册和注销
     */
    @Autowired
    private NacosServiceRegistry nacosServiceRegistry;

    /**
     * Spring Cloud 服务注册信息
     */
    @Autowired
    private Registration registration;

    /**
     * 初始化方法，在类加载完成后执行
     * <p>
     * 启动一个线程，定期检查服务注册中心中的服务实例情况，
     * 动态决定当前服务的角色，并根据情况进行服务的注册或注销。
     */
    @PostConstruct
    public void init() {
        final String consumerServiceName = this.applicationName + "-consumer";

        CachedThreadPoolSingleton.getInstance().execute(() -> {
            while (true) {
                try {
                    // 获取 Nacos 命名服务实例
                    NamingService namingService = nacosDiscoveryProperties.namingServiceInstance();

                    // 检查是否有消费者实例
                    List<Instance> consumerInstances = namingService.getAllInstances(consumerServiceName);
                    if (consumerInstances != null && !consumerInstances.isEmpty()) {
                        log.info("已存在【消费】服务，当前服务用于提供【查询】服务");

                        // 标注当前服务非消费服务
                        CacheManager.setConsumerService(false);
                        break;
                    }

                    // 检查是否有提供者实例
                    List<Instance> providerInstances = namingService.getAllInstances(this.applicationName);
                    if (providerInstances != null && !providerInstances.isEmpty()) {
                        log.info("发现首个服务，将其转换为【消费】服务");

                        // 注销当前服务实例
                        nacosServiceRegistry.deregister(registration);

                        // 修改服务角色
                        nacosDiscoveryProperties.setService(consumerServiceName);

                        // 重新注册为消费者角色
                        nacosServiceRegistry.register(registration);

                        // 标注当前服务为消费服务
                        CacheManager.setConsumerService(true);

                        // 开启遥测解析MQ消费线程
                        FrameDataMsgConsumer.startConsumerThreads();

                        // 开启遥测数据从MQ拉取入库线程
                        PGFrameDataConsumer.startConsumerThreads();
                        PGPackageDataConsumer.startConsumerThreads();
                        TDFrameDataConsumer.startConsumerThreads();
                        TDPackageDataConsumer.startConsumerThreads();
                        break;
                    }

                    log.info("等待服务注册到Nacos上,500ms后重试...");
                    // 如果没有找到相关实例，500毫秒后重试
                    ThreadUtil.safeSleep(500);
                } catch (Exception e) {
                    log.error("服务注册到Nacos异常", e);
                }
            }
        });
    }
}
