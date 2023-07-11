package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.dto.frame.QueryFrameDTO;
import com.ht.cloud.entity.SDatablock;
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
public interface SDatablockMapper extends BaseMapper<SDatablock> {

    @Select("<script> select gu_id,sd_itime,sd_flag as flag,sd_crcresult,sd_framecnt as count,sd_startime as time,SUBSTRING(sd_bin,1,16) as sd_bin from S_DataBlock where  " +
            "sd_itime BETWEEN  #{query.startTime} AND #{query.endTime} " +
            " <if test='null != query.flag'>" +
            "   and SD_Flag = #{query.flag}"
            +" </if>"
            +" order by sd_itime desc ${query.limitSql} </script>")
    //###############
    List<SDatablock> listPage(@Param("query") QueryFrameDTO query);

}
