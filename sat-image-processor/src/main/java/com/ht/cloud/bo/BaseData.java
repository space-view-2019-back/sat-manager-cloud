package com.ht.cloud.bo;

import com.ht.cloud.enums.SatelliteEnum;
import com.ht.cloud.util.BigDecimalUtil;
import com.ht.cloud.utils.DateUtil;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@NoArgsConstructor
@Data
public abstract class BaseData {

    public SatelliteEnum satellite = SatelliteEnum.XMU1;

    public String getFolder(BigDecimal lastTime) {
        BigDecimal times = getUtcTime(lastTime);
        if (getImageTime().longValue() - lastTime.longValue() > 30 * 60) {
            times = getUtcTime();
        }
        return DateUtil.formatByDefault(times.longValue() * 1000, "yyyyMMdd_HHmmss");
    }

    public BigDecimal getUtcTime() {
        return getUtcTime(getImageTime());
    }

    public BigDecimal getUtcTime(BigDecimal lastTime) {
        return BigDecimalUtil.add(BigDecimal.valueOf(1341100800), lastTime);
    }

    public abstract BigDecimal getImageTime();

}
