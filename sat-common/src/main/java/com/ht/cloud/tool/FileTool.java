package com.ht.cloud.tool;


import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.RegexUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2022-06-13
 **/

@Slf4j
public class FileTool {
    /**
     * 一键删除项目中无用文件
     */
    public static void main(String[] args) {
        String from = "D:\\WorkSpace\\ht\\sat-manager-cloud-custom-package\\sat-basic\\src\\main\\java\\com\\ht\\cloud\\entity";
        String to = "D:\\WorkSpace\\ht\\sat-manager-cloud-custom-package\\sat-common\\src\\main\\java\\com\\ht\\cloud\\entity";
        mergeFolderFiles(from, to);
    }

    /**
     * 合并两文件夹中的文件
     */
    public static void mergeFolderFiles(String from, String to) {
        File fromFolder = new File(from); // 源文件夹
        File toFolder = new File(to); // 被合并到的文件夹
        File[] fromFiles = fromFolder.listFiles();
        File[] toFiles = toFolder.listFiles();
        List<String> toFileNames = Arrays.stream(toFiles).map(e -> e.getName()).collect(Collectors.toList());

        /* 将文件合并到指定文件夹 */
        for (File fromFile : fromFiles) {
            if (fromFile.isDirectory()) {
                continue;
            }
            String fromFileName = fromFile.getName();
            if (toFileNames.contains(fromFileName)) {
                log.info("文件{}已在目标文件夹中存在!", fromFileName);
                continue;
            }
            log.info("文件{}已移动到文件夹{}", fromFileName, toFolder.getAbsolutePath());
            FileUtil.move(fromFile, toFolder, false);
        }
    }

    /**
     * 根据正则规则清除文件
     */
    public static void cleanFiles() {
        String basePath = "D:\\WorkSpace\\ht\\sat-manager-cloud";
        String fileRegex = "JacksonConfig.*";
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
