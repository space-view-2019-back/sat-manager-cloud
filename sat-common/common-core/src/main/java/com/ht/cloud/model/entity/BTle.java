package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2020-11-26
 */
@Data
@Accessors(chain = true)
@NoArgsConstructor
public class BTle implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * TLE名称
     */
    private String name;

    /**
     * 两行数第一行
     */
    private String tleLine1;

    /**
     * 两行数第二行
     */
    private String tleLine2;

    /**
     * 两行数获取时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime insertTime;

    /**
     * 两行数星历时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime tleTime;

    /**
     * b_satellite表id
     */
    private Long satelliteId;

    public BTle(String tleLine1, String tleLine2) {
        this.tleLine1 = tleLine1;
        this.tleLine2 = tleLine2;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        BTle bTle = (BTle) o;

        /* 使用Duration<2避免毫秒值格式化后差异 */
        return Math.abs(Duration.between(tleTime, bTle.tleTime).getSeconds()) < 2 &&
                Objects.equals(satelliteId, bTle.satelliteId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(DateUtil.formatByDefault(tleTime), satelliteId);
    }

    /**
     * 获取轨道周期（纳秒）
     */
    public Long getOrbitalPeriod() {
        String periodNumPerDay = StrUtil.deleteWhitespace(tleLine2.substring(52, 63));

        /* 一天拥有的纳秒数 */
        long nanoSecondsPerDay = 24 * 3600L * 1000 * 1000000L;

        /* 计算轨道周期 */
        return (long) (nanoSecondsPerDay / Double.parseDouble(periodNumPerDay));
    }

    /**
     * 获取累计轨道周期
     */
    public Integer getTotalOrbitalPeriod() {
        String totalPeriodNum = StrUtil.deleteWhitespace(tleLine2.substring(63, 68));
        return Integer.parseInt(totalPeriodNum);
    }

}
