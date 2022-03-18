 package com.ht.cloud.util;

import java.io.File;

import cn.hutool.core.io.FileUtil;

public class FileUtils extends FileUtil{

    public static void checkFolder(String folderPath) {
        File file = new File(folderPath);
        if (!file.exists()) {
            file.mkdirs();
        }
        FileUtil.clean(file);
    }
}
