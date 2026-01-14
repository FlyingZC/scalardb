package com.scalar.db.dataloader.core;

/** The constants that are used in the com.scalar.dataloader.core package */
public class Constants { // 常量类，用于定义data-loader核心模块中使用的各种常量值，包括表查找键格式、事务状态消息和CSV特殊值表示等
  /**
   * Format string used for table lookup keys. It expects two string arguments: the namespace and
   * the table name, respectively.
   *
   * <p>Example: {@code String.format(TABLE_LOOKUP_KEY_FORMAT, "ns", "table")} will result in
   * "ns.table".
   */
  public static final String TABLE_LOOKUP_KEY_FORMAT = "%s.%s"; // 表查找键的格式字符串，用于构建"命名空间.表名"形式的键，便于在数据加载过程中快速定位表，例如："ns.table"
  /**
   * Status message used to indicate that a transaction was aborted as part of a batch transaction
   * failure.
   */
  public static final String ABORT_TRANSACTION_STATUS = // 事务中止状态消息，用于在批量事务失败时标记事务已被中止，帮助用户了解数据加载失败的原因
      "Transaction aborted as part of batch transaction aborted";
  /**
   * Special null value representation used for TEXT data type columns in CSV files.
   *
   * <p>This value is used to distinguish between an empty string and a null value in CSV exports
   * and imports. When exporting, null TEXT values are converted to this string. When importing,
   * this string is converted back to null for TEXT columns.
   */
  public static final String CSV_TEXT_NULL_VALUE = "\\N"; // CSV文件中TEXT类型列的特殊null值表示，用于区分空字符串和真正的null值，导出时将null转换为"\N"，导入时将"\N"还原为null
}
