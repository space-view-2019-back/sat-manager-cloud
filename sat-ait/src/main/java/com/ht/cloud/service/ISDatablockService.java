package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.frame.QueryFrameDTO;
import com.ht.cloud.dto.frame.QueryFrameDetailDTO;
import com.ht.cloud.entity.SDatablock;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.vo.FrameDetailVO;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
public interface ISDatablockService extends IService<SDatablock> {

    PageDTO<SDatablock> listPage(QueryFrameDTO query);

    FrameDetailVO frameDetail(QueryFrameDetailDTO query);

    String showBin(QueryFrameDetailDTO query);
}
