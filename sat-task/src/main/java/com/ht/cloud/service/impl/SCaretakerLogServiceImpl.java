package com.ht.cloud.service.impl;

import com.ht.cloud.entity.SCaretakerLog;
import com.ht.cloud.dao.mapper.SCaretakerLogMapper;
import com.ht.cloud.service.ISCaretakerLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
@Service
public class SCaretakerLogServiceImpl extends ServiceImpl<SCaretakerLogMapper, SCaretakerLog> implements ISCaretakerLogService {

	@Autowired
	SCaretakerLogMapper caretakerLogMapper;
	
	@Override
	public Long logCount(Long planId, Integer planType) {
		return caretakerLogMapper.logCount(planId,planType);
	}

}
