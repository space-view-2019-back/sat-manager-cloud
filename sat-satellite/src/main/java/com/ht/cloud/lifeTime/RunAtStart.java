package com.ht.cloud.lifeTime;

import com.alibaba.fastjson.JSON;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.service.IBPackageService;
import com.ht.cloud.service.IRedisService;
import com.sun.jndi.cosnaming.CNCtx;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IBPackageService packageService;
    @Autowired
    IRedisService redisService;

    @Override
    public void run(ApplicationArguments args) {
        this.cachePkgCodeBPkgMap();
    }
    /**
     * 缓存key-pkgFlag value-bPkg的Map
     */
    public void cachePkgCodeBPkgMap() {
        Map<Long, List<BPackage>> collect = packageService.list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));
        collect.forEach((satelliteId, packageList) -> {
            Map<String, String> pkgCodeBPkgMap = new HashMap<>();
            packageList.forEach(pkg -> {
                pkgCodeBPkgMap.put(pkg.getPkgFlag(), JSON.toJSONString(pkg));
            });
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_BPACKAGE_SATELLITEID_PKGFLAG_BPKG, satelliteId), pkgCodeBPkgMap);
        });
    }

}
