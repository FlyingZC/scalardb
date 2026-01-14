package com.scalar.db.dataloader.core.dataimport.task.mapping;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTable;
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTableFieldMapping;

/** To map source data to target columns using the control file mappings */ // 用于将源数据映射到目标列的工具类，基于控制文件中的字段映射配置进行数据转换
public class ImportDataMapping { // 数据导入映射工具类，负责根据控制文件配置将源数据字段映射到目标表列名

  /**
   * * Update the source data replace the source column name with the target column name according
   * to control file table data
   *
   * @param source source data
   * @param controlFileTable control file table to map source data
   */ // 静态方法：根据控制文件表配置，将源数据中的字段名替换为目标列名，实现数据字段映射转换
  public static void apply(ObjectNode source, ControlFileTable controlFileTable) { // 应用字段映射：遍历控制文件中的所有映射规则，将源字段数据复制到目标列名并删除原字段
    // Copy the source field data to the target column if missing
    for (ControlFileTableFieldMapping mapping : controlFileTable.getMappings()) { // 遍历控制文件表中的所有字段映射配置项
      String sourceField = mapping.getSourceField(); // 获取当前映射配置中的源字段名称
      String targetColumn = mapping.getTargetColumn(); // 获取当前映射配置中的目标列名称

      if (source.has(sourceField) && !source.has(targetColumn)) { // 检查源数据中是否存在源字段且目标列不存在，避免覆盖已有数据
        source.set(targetColumn, source.get(sourceField)); // 将源字段的数据值设置到目标列名下，实现字段重命名
        source.remove(sourceField); // 删除原始源字段，完成字段名的彻底替换
      }
    }
  }
}
