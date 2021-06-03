package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.SCaretakerLogBO;
import com.ht.cloud.dao.mapper.SCaretakerLogMapper;
import com.ht.cloud.entity.SCaretakerLog;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.service.ISCaretakerLogService;
import com.ht.cloud.vo.QueryServiceLogVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
@Service
public class SCaretakerLogServiceImpl extends ServiceImpl<SCaretakerLogMapper, SCaretakerLog> implements ISCaretakerLogService {

    @Autowired
    private SCaretakerLogMapper caretakerLogMapper;

    @Override
    public List<SCaretakerLogBO> queryCareTakerLog(Page<SCaretakerLogBO> page, QueryServiceLogVo query) {
        return caretakerLogMapper.queryCareTakerLog(page,query);
    }
}
