package com.ht.info.service;

import com.ht.cloud.entity.SDingTalkLog;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-10-13
 */
public interface ISDingTalkLogService extends IService<SDingTalkLog> {
    void save(DingTalkLogEnum dingTalkLogEnum, String title, String content
            , String webhook, Long satelliteId, Boolean isSendSuccess);
}
