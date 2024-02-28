package com.ht.cloud.lifecycle;

import com.ht.cloud.crawler.TleCrawler;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Profile("!test")
@Slf4j
@Component
@Order()
public class RunAtStart implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) {

    }

    /**
     * 爬取卫星Tle数据
     */
    @Scheduled(cron = "0 0/5 * * * ?")
    public void getTleData() {
        TleCrawler crawler = new TleCrawler();
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                crawler.crawl();
            } catch (Exception e) {
                log.error(e.getMessage(), e);
            }
        });
    }
}
