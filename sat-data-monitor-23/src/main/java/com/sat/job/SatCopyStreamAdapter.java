package com.sat.job;

import cn.hutool.core.util.NumberUtil;
import com.sat.utils.CalcUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.net.io.CopyStreamAdapter;

@Slf4j
public class SatCopyStreamAdapter extends CopyStreamAdapter {

    private String fileName;
    private long totalSize;
    private String totalMb;
    private int printCount = 0;

    public SatCopyStreamAdapter(String fileName, long totalSize, String totalMb) {
        this.fileName = fileName;
        this.totalSize = totalSize;
        this.totalMb = totalMb;
    }

    @Override
    public void bytesTransferred(long totalBytesTransferred, int bytesTransferred, long streamSize) {
        printCount++;
        if(printCount == 1000
            || totalBytesTransferred == totalSize){
            printCount = 0;
            /** 通过计算已经上传大小和总大小的百分比获取上传进度。 */
            log.info("{} 总大小 {} ，当前已上传 {} ，进度{}% ",fileName,totalMb,
                    CalcUtils.getFileMb(totalBytesTransferred),String.format("%.4f",NumberUtil.mul(100.0,NumberUtil.div(totalBytesTransferred,totalSize))));
        }

    }

}
