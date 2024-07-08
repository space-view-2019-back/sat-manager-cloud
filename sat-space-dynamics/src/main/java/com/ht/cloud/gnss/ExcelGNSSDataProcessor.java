package com.ht.cloud.gnss;

/**
 * 读取 Excel 文件，获取有效定位数据
 *
 * @return 有效定位数据列表
 * @throws IOException
 */

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

public class ExcelGNSSDataProcessor {
    private static final int START_ROW_INDEX = 1;
    private static final int COLUMN_COUNT = 13;
    private static final int[] FILTERED_COLUMN_INDEX = {2, 4, 5, 6, 7, 8, 9, 10, 12};
    private static final String VALID_STATUS = "1-定位数据有效";

    public static List<String[]> processExcelFile(String filePath) throws IOException {
        // // Read the Excel file
        // try (InputStream is = new FileInputStream(new File(filePath));
        //      Workbook workbook = StreamingReader.builder()
        //              .rowCacheSize(100)
        //              .bufferSize(4096)
        //              .open(is)) {
        //     // Initialize the list for valid data
        //     List<String[]> validData = new ArrayList<>();
        //     // Get the first sheet
        //     Sheet sheet = workbook.getSheetAt(0);
        //     // Traverse the Excel sheet and extract valid GNSS data
        //     for (Row row : sheet) {
        //         if (row.getRowNum() < START_ROW_INDEX) {
        //             continue;
        //         }
        //         // Check if the location status is valid
        //         String status = row.getCell(COLUMN_COUNT - 1, Row.MissingCellPolicy.CREATE_NULL_AS_BLANK).getStringCellValue();
        //         if (!status.equals(VALID_STATUS)) {
        //             continue;
        //         }
        //         // Extract the cell values for the filtered columns in the row
        //         String[] rowData = new String[FILTERED_COLUMN_INDEX.length];
        //         for (int i = 0; i < FILTERED_COLUMN_INDEX.length; i++) {
        //             rowData[i] = row.getCell(FILTERED_COLUMN_INDEX[i], Row.MissingCellPolicy.CREATE_NULL_AS_BLANK).getStringCellValue();
        //         }
        //         // Remove null values from the extracted data
        //         for (int i = 0; i < rowData.length; i++) {
        //             rowData[i] = rowData[i] == null ? "" : rowData[i];
        //         }
        //         // Add the extracted row data to the valid data list
        //         validData.add(rowData);
        //     }
        //     // Return the list of valid GNSS data
        //     return validData;
        // }
        return null;
    }


    public static void writeDataToExcel(List<String[]> data, String filePath) throws IOException {
        // 创建工作簿
        Workbook workbook = new XSSFWorkbook();

        // 创建工作表
        Sheet sheet = workbook.createSheet("Data");

        // 写入数据
        int rowNumber = 0;
        for (String[] rowData : data) {
            Row row = sheet.createRow(rowNumber++);
            int columnNumber = 0;
            for (String cellData : rowData) {
                Cell cell = row.createCell(columnNumber++);
                cell.setCellValue(cellData);
            }
        }

        // 保存文件
        try (FileOutputStream outputStream = new FileOutputStream(filePath)) {
            workbook.write(outputStream);
        }

        // 关闭工作簿
        workbook.close();
    }

    // 测试
    public static void main(String[] args) throws IOException {
        // 读取xlsx数据
        ExcelGNSSDataProcessor excelGNSSDataProcessor = new ExcelGNSSDataProcessor();
        List<String[]> validData = excelGNSSDataProcessor.processExcelFile("D:/gnss/TM02_20230324000000-20230430000000_withUnit.xlsx");

        // 将数据保存至Excel
        String outputFilePath = "D:/gnss/TM02_20230324000000-20230430000000.xlsx";
        writeDataToExcel(validData, outputFilePath);

        System.out.println("数据保存成功至：" + outputFilePath);
    }
}
