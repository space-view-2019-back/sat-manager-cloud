package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.model.dto.satellite.SaveSatelliteVo;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.SMenuResource;
import com.ht.cloud.model.entity.SUser;
import com.ht.cloud.model.vo.satellite.ShowSatelliteVo;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.ExtendedStpUtil;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private IRedisService redisService;

    @Autowired
    private BSatelliteMapper satelliteMapper;

    @Autowired
    private IDEnumerateService enumerateService;

    @Override
    public BSatellite getSatellite(Long id) {
        Object obj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, id.toString());
        if (ObjectUtil.isEmpty(obj)) {
            BSatellite satellite = getById(id);
            if (ObjectUtil.isEmpty(satellite)) {
                return new BSatellite();
            }
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, id.toString(), JacksonUtil.toJsonString(satellite));
            return satellite;
        }
        return JacksonUtil.parseObject(obj.toString(), BSatellite.class);
    }

    @Override
    public List<ShowSatelliteVo> getList(Long constellationId, String cnName) {
        return satelliteMapper.queryList(constellationId, cnName);
    }

    @Override
    public void updateSatellite(SaveSatelliteVo vo) {
        satelliteMapper.updateSatellite(vo);
    }

    @Override
    public Set<Long> getAssignSatelliteId() {
        SUser user = ExtendedStpUtil.getLoginInfo();
        return user.getMenuResources()
                .stream()
                .filter(e -> "screen".equals(e.getCode()))
                .map(SMenuResource::getSatelliteId)
                .collect(Collectors.toSet());
    }


    @Override
    public Long getAssignSatellite(String satelliteCode) {
        return JacksonUtil.jsonToMap(enumerateService.getValue("SATELLITE_LIST_8511"), String.class, Long.class).get(satelliteCode);
    }

}
