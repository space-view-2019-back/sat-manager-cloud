package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.BUrgentTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
public interface BUrgentTaskMapper extends BaseMapper<BUrgentTask> {
    @DS("qxsj-dp")
    @Select("INSERT INTO b_urgent_task ( id, start_time, end_time, geom, centre_point, priority, cloud_percent, user_id, satellite_id )\n" +
            "VALUES\n" +
            "\t( #{urgentTask.id},#{urgentTask.startTime},#{urgentTask.endTime},ST_GeomFromGeoJSON('${urgentTask.geom}'),#{urgentTask.centrePoint},#{urgentTask.priority},#{urgentTask.cloudPercent},#{urgentTask.userId},#{urgentTask.satelliteId} )")
    void saveUrgentTask(@Param("urgentTask") BUrgentTask bUrgentTask);
}
