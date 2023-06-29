package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.BPkg;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.vo.SelectVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@DS("#ait-ds")
public interface BPkgMapper extends BaseMapper<BPkg> {

    @Select("select concat('SAT_',${tuid},'_',${guid},'_',PKG_CODE) as value,concat(PKG_CODE,'_',PKG_DESC) as label from B_PKG where PARENT_GUID = #{guid} order by PKG_CODE desc")
    List<SelectVO> getPackageList(@Param("tuid") Long tuid ,@Param("guid") Long guid);

}
