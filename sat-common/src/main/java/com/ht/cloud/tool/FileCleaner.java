package com.ht.cloud.tool;


import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.RegexUtil;

import java.io.File;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2022-06-13
 **/

public class FileCleaner {
    /**
     * 一键删除项目中无用文件
     */
    public static void main(String[] args) {
        String basePath = "D:\\WorkSpace\\ht\\sat-manager-cloud";
        String fileRegex = ".*CaretakerLog.*";
        List<File> files = FileUtil.listFilesDeeply(basePath, fileRegex);

        System.out.println(RegexUtil.test("CaretakerLogApproval", ".*CaretakerLogApproval.*"));
        String movePath = "E:\\removedFiles";
        files.forEach(file -> {
            String parent = file.getParent().replace(basePath, "");
            String targetPath = movePath + parent + File.separator;
            File targetFloder = new File(targetPath);
            if (!targetFloder.exists()) {
                targetFloder.mkdirs();
            }
            FileUtil.copy(file, targetFloder, true);
            file.delete();
        });
    }
}
