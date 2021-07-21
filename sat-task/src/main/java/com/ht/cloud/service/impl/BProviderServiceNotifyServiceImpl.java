package com.ht.cloud.service.impl;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BProviderServiceNotifyMapper;
import com.ht.cloud.entity.BProviderServiceNotify;
import com.ht.cloud.service.IBProviderServiceNotifyService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-07-16
 */
@Service
public class BProviderServiceNotifyServiceImpl extends ServiceImpl<BProviderServiceNotifyMapper, BProviderServiceNotify> implements IBProviderServiceNotifyService {


//    @Override
//    public <T> T executeApi(Long providerId, HuanYuApiEnum apiEnum, Object paramObj) {
//        BProviderServiceNotify serviceInfo = lambdaQuery().eq(BProviderServiceNotify::getProviderId, providerId)
//           .eq(BProviderServiceNotify::getFunCode, apiEnum.getFunCode()).one();
//        
//        SatHttpUtil.execute(serviceInfo, paramObj, apiEnum.getRetClass())
//        
//        
//        
//        switch (apiEnum) {
//                case WORK_PLAN:
//                
//                break;
//            case EMERGENCY_APPLY:
//                
//                break;
//            default:
//                break;
//        }
//        
//         return null;
//    }

}
