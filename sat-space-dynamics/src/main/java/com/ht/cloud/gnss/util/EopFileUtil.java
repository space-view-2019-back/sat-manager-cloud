package com.ht.cloud.gnss.util;

import cn.hutool.http.HttpUtil;
import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.StrUtil;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class EopFileUtil {

    public static File downloadEopAllFile() throws IOException {
        String filePath = System.getProperty("java.io.tmpdir") + File.separator + "EOP-All.txt";
        File file = new File(filePath);
        if (file.exists()) {
            file.delete();
        }
        file.createNewFile();
        HttpUtil.downloadFile("http://celestrak.org/SpaceData/EOP-All.txt", filePath);
        return file;
    }

    /**
     * 合并Observed与Forecasted数据，并去除数据以外的无关内容
     */
    public static File combineObservedAndForecasted() throws IOException {
        String eopAllFilePath = System.getProperty("java.io.tmpdir") + File.separator + "EOP-All.txt";
        String eopFilePath = System.getProperty("java.io.tmpdir") + File.separator + "EOP-file.txt";

        String eopAllFileContent = FileUtil.readUtf8String(eopAllFilePath);
        String observedData = StrUtil.subBetween(eopAllFileContent, "BEGIN OBSERVED" + System.lineSeparator(), System.lineSeparator() + "END OBSERVED");
        String forecastedData = StrUtil.subBetween(eopAllFileContent, "BEGIN PREDICTED", System.lineSeparator() + "END PREDICTED");

        File eopFile = new File(eopFilePath);
        if (eopFile.exists()) {
            eopFile.delete();
        }
        eopFile.createNewFile();
        FileUtil.writeString(observedData + forecastedData, eopFilePath, StandardCharsets.UTF_8);
        return eopFile;
    }
}



