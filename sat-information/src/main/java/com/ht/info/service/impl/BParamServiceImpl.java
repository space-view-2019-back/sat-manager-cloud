package com.ht.info.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.info.dao.mapper.BParamMapper;
import com.ht.info.service.IBParamService;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Service
public class BParamServiceImpl extends ServiceImpl<BParamMapper, BParam> implements IBParamService {

	@Autowired
	public IRedisService redisService;
	
    @Override
    public List<BParam> listParamByCondition(BParam param) {
        LambdaQueryWrapper<BParam> lambdaQuery = Wrappers.lambdaQuery(BParam.class);
        String id = param.getId();
        String paraCode = param.getParaCode();
        String paraCodeType = param.getParaCodeType();
        String paraName = param.getParaName();
        Integer satelliteId = param.getSatelliteId();

        lambdaQuery.eq(StrUtil.isNotBlank(id), BParam::getId, id)
                .likeRight(StrUtil.isNotBlank(paraCode), BParam::getParaCode, paraCode)
                .likeRight(StrUtil.isNotBlank(paraCodeType), BParam::getParaCode, paraCodeType)
                .like(StrUtil.isNotBlank(paraName), BParam::getParaName, paraName)
                .eq(satelliteId != null, BParam::getSatelliteId, satelliteId)
                .orderByAsc(BParam::getParaCode);
        return this.list(lambdaQuery);
    }

    /**
     * 根据卫星ID 和 参数代号获取对应的信息
     */
	@Override
	public BParam getEntityByCache(Long satelliteId, String paraCode) {
		String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BPARAM_SATELLITE_ID_PARA_CODE, satelliteId,paraCode);
		Object redisObj =   redisService.get(redisKey);
		if(ObjectUtils.isEmpty(redisObj)) {
			BParam ety = lambdaQuery().eq(BParam::getSatelliteId, satelliteId)
									  .eq(BParam::getParaCode, paraCode).one();
			redisService.set(redisKey,  JacksonUtil.toJsonString(redisObj));
			return ety;
		}
		return JacksonUtil.parseObject(redisService.get(redisKey).toString(), BParam.class);
	}
}
