package com.scalar.db.dataloader.cli.command.dataimport;

import com.scalar.db.dataloader.cli.ScalarDbMode;
import com.scalar.db.dataloader.core.FileFormat;
import com.scalar.db.dataloader.core.dataimport.ImportMode;
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileValidationLevel;
import picocli.CommandLine;

@SuppressWarnings("deprecation")
public class ImportCommandOptions { // 导入命令选项类，负责封装和管理数据导入命令的所有命令行参数配置，使用 Picocli 框架实现命令行参数解析

  public static final String FILE_OPTION_NAME_LONG_FORMAT = "--file"; // 文件选项的长格式名称常量
  public static final String MAX_THREADS_OPTION = "--max-threads"; // 最大线程数选项的长格式名称常量
  public static final String MAX_THREADS_OPTION_SHORT = "-mt"; // 最大线程数选项的短格式名称常量
  public static final String DEPRECATED_THREADS_OPTION = "--threads"; // 已弃用的线程数选项名称常量

  public static final String ENABLE_LOG_SUCCESS_RECORDS_OPTION = "--enable-log-success"; // 启用成功记录日志选项的长格式名称常量
  public static final String ENABLE_LOG_SUCCESS_RECORDS_OPTION_SHORT = "-ls"; // 启用成功记录日志选项的短格式名称常量
  public static final String DEPRECATED_LOG_SUCCESS_RECORDS_OPTION = "--log-success"; // 已弃用的成功记录日志选项名称常量

  @CommandLine.Option(
      names = {"--mode", "-m"},
      description = "ScalarDB mode (STORAGE, TRANSACTION) (default: STORAGE)",
      paramLabel = "<MODE>",
      defaultValue = "STORAGE")
  protected ScalarDbMode scalarDbMode; // ScalarDB 运行模式，支持 STORAGE（存储模式）和 TRANSACTION（事务模式）两种，默认为 STORAGE 模式，决定了导入操作是否使用分布式事务

  @CommandLine.Option(
      names = {"--config", "-c"},
      paramLabel = "<CONFIG_FILE>",
      description = "Path to the ScalarDB configuration file (default: scalardb.properties)",
      defaultValue = "scalardb.properties")
  protected String configFilePath; // ScalarDB 配置文件的路径，包含数据库连接信息、存储配置等关键参数，默认为当前目录下的 scalardb.properties 文件

  @CommandLine.Option(
      names = {FILE_OPTION_NAME_LONG_FORMAT, "-f"},
      paramLabel = "<SOURCE_FILE>",
      description = "Path to the import source file",
      required = true)
  protected String sourceFilePath; // 导入源文件的路径，支持 JSON、CSV、JSONL 等格式，是必填参数，指定要导入的数据文件位置

  @CommandLine.Option(
      names = {"--max-threads", "-mt"},
      paramLabel = "<MAX_THREADS>",
      description =
          "Maximum number of threads to use for parallel processing (default: number of available processors)")
  protected Integer maxThreads; // 并行处理时使用的最大线程数，用于控制数据导入的并发度，默认值为系统可用的处理器数量，影响导入性能

  /**
   * @deprecated As of release 3.17.0. Will be removed in release 4.0.0. Use --max-threads instead
   */
  @Deprecated
  @CommandLine.Option(
      names = {DEPRECATED_THREADS_OPTION},
      paramLabel = "<THREADS>",
      description = "Deprecated: Use --max-threads instead",
      hidden = true)
  protected Integer threadsDeprecated; // 已弃用的线程数配置项，保留用于向后兼容，自 3.17.0 版本起弃用，将在 4.0.0 版本移除，应使用 --max-threads 替代

  @CommandLine.Option(
      names = {"--namespace", "-ns"},
      paramLabel = "<NAMESPACE>",
      description = "ScalarDB namespace containing the table to import data into")
  protected String namespace; // ScalarDB 命名空间，用于逻辑隔离不同的数据表集合，类似于数据库中的 schema 概念，指定数据导入的目标命名空间

  @CommandLine.Option(
      names = {"--table", "-t"},
      paramLabel = "<TABLE_NAME>",
      description = "Name of the ScalarDB table to import data into")
  protected String tableName; // ScalarDB 表名，指定数据导入的目标表，表必须存在于指定的命名空间中，且表结构需与导入数据匹配

  @CommandLine.Option(
      names = {"--control-file", "-cf"},
      paramLabel = "<CONTROL_FILE>",
      description = "Path to the JSON control file for data mapping")
  protected String controlFilePath; // 控制文件路径，JSON 格式的配置文件，用于定义源数据字段到目标表字段的映射关系、数据转换规则等复杂的导入逻辑

  /**
   * @deprecated As of release 3.17.0. Will be removed in release 4.0.0. Use --enable-log-success
   *     instead
   */
  @Deprecated
  @CommandLine.Option(
      names = {"--log-success"},
      description = "Deprecated: Use --enable-log-success",
      hidden = true)
  protected boolean logSuccessRecordsDeprecated; // 已弃用的成功记录日志开关，保留用于向后兼容，自 3.17.0 版本起弃用，将在 4.0.0 版本移除，应使用 --enable-log-success 替代

  @CommandLine.Option(
      names = {"--enable-log-success", "-ls"},
      description = "Enable logging of successfully processed records (default: false)",
      defaultValue = "false")
  protected boolean enableLogSuccessRecords; // 是否记录成功处理的记录到日志文件，默认为 false，启用后会在日志文件中记录每条成功导入的记录详细信息

  @CommandLine.Option(
      names = {"--log-dir", "-ld"},
      paramLabel = "<LOG_DIR>",
      description = "Directory where log files should be stored (default: logs)",
      defaultValue = "logs")
  protected String logDirectory; // 日志文件存储目录，用于存放导入过程中的日志文件，包括成功记录、失败记录等，默认为当前目录下的 logs 文件夹

  @CommandLine.Option(
      names = {"--format", "-fmt"},
      paramLabel = "<FORMAT>",
      description = "Format of the import source file (JSON, CSV, JSONL) (default: JSON)",
      defaultValue = "JSON")
  protected FileFormat sourceFileFormat; // 源文件格式，支持 JSON、CSV、JSONL 三种格式，默认为 JSON，决定了数据解析器如何读取和解析源文件

  @CommandLine.Option(
      names = {"--require-all-columns", "-rac"},
      description = "Require all columns to be present in the source file (default: false)",
      defaultValue = "false")
  protected boolean requireAllColumns; // 是否要求源文件包含目标表的所有列，默认为 false，启用后如果源文件缺少某些列则导入失败，确保数据完整性

  @CommandLine.Option(
      names = {"--pretty-print", "-pp"},
      description = "Enable pretty printing for JSON output (default: false)",
      defaultValue = "false")
  protected boolean prettyPrint; // 是否启用 JSON 格式化输出，默认为 false，启用后生成的 JSON 日志文件会进行格式化缩进，提高可读性

  @CommandLine.Option(
      names = {"--ignore-nulls", "-in"},
      description = "Ignore null values in the source file during import (default: false)",
      defaultValue = "false")
  protected boolean ignoreNullValues; // 是否忽略源文件中的 null 值，默认为 false，启用后遇到 null 值时会跳过该字段的导入，避免覆盖目标表中的现有数据

  @CommandLine.Option(
      names = {"--log-raw-record", "-lr"},
      description = "Include the original source record in the log file output (default: false)",
      defaultValue = "false")
  protected boolean logRawRecord; // 是否在日志文件中包含原始源记录，默认为 false，启用后会在日志中记录导入前的原始数据，便于问题排查和数据追溯

  @CommandLine.Option(
      names = {"--control-file-validation", "-cfv"},
      paramLabel = "<VALIDATION_LEVEL>",
      description =
          "Level of validation to perform on control file data mappings (FULL, KEYS, MAPPED) (default: MAPPED)",
      defaultValue = "MAPPED")
  protected ControlFileValidationLevel controlFileValidation; // 控制文件验证级别，支持 FULL（完整验证）、KEYS（仅验证键）、MAPPED（仅验证映射字段）三种级别，默认为 MAPPED，控制对控制文件中数据映射的严格程度

  @CommandLine.Option(
      names = {"--import-mode", "-im"},
      paramLabel = "<IMPORT_MODE>",
      description = "Import mode (INSERT, UPDATE, UPSERT) (default: INSERT)",
      defaultValue = "INSERT")
  protected ImportMode importMode; // 导入模式，支持 INSERT（插入）、UPDATE（更新）、UPSERT（插入或更新）三种模式，默认为 INSERT，决定了数据导入时的写入行为

  @CommandLine.Option(
      names = {"--delimiter", "-d"},
      paramLabel = "<DELIMITER>",
      description = "Delimiter character used in the CSV import file (default: comma for CSV)",
      defaultValue = ",")
  protected char delimiter; // CSV 文件的分隔符，默认为逗号，用于解析 CSV 格式的源文件，支持自定义分隔符以适应不同的 CSV 文件格式

  @CommandLine.Option(
      names = {"--header", "-hdr"},
      paramLabel = "<HEADER>",
      description =
          "Header row for the CSV/TSV import file (default: use the first line as the header)")
  protected String customHeaderRow; // 自定义表头行，用于 CSV/TSV 导入文件，默认使用文件第一行作为表头，可手动指定表头以跳过文件中的实际表头行

  @CommandLine.Option(
      names = {"--data-chunk-size", "-dcs"},
      paramLabel = "<DATA_CHUNK_SIZE>",
      description =
          "Maximum number of records to be included in a single data chunk (default: 500)",
      defaultValue = "500")
  protected int dataChunkSize; // 单个数据块包含的最大记录数，默认为 500，用于将大批量数据分块处理，避免内存溢出并提高处理效率

  @CommandLine.Option(
      names = {"--transaction-size", "-ts"},
      paramLabel = "<TRANSACTION_SIZE>",
      description =
          "Maximum number of put operations that are grouped together into one ScalarDB distributed transaction, only supported in ScalarDB transaction mode (default: 100)",
      defaultValue = "100")
  protected int transactionSize; // 单个分布式事务中包含的最大 put 操作数，默认为 100，仅在 ScalarDB 事务模式下生效，控制事务的粒度和性能

  @CommandLine.Option(
      names = {"--split-log-mode", "-slm"},
      paramLabel = "<SPLIT_LOG_MODE>",
      description = "Split log file into multiple files based on data chunks (default: false)",
      defaultValue = "false")
  protected boolean splitLogMode; // 是否按数据块分割日志文件，默认为 false，启用后会为每个数据块生成独立的日志文件，便于并行处理和日志管理

  @CommandLine.Option(
      names = {"--data-chunk-queue-size", "-qs"},
      paramLabel = "<DATA_CHUNK_QUEUE_SIZE>",
      description =
          "Maximum number of data chunks that can be kept at a time for processing (default: 256)",
      defaultValue = "256")
  protected int dataChunkQueueSize; // 数据块队列的最大容量，默认为 256，控制内存中同时缓存的数据块数量，影响内存使用和处理吞吐量的平衡

  /**
   * Applies deprecated option values if they are set.
   *
   * <p>This method is called AFTER validateDeprecatedOptions(), so we are guaranteed that both the
   * deprecated and new options were not specified together. If we reach this point, only the
   * deprecated option was provided by the user.
   */
  public void applyDeprecatedOptions() { // 应用已弃用选项的值到新选项，确保向后兼容性，该方法在 validateDeprecatedOptions() 之后调用，保证不会同时使用新旧选项
    // If the deprecated option is set, use its value
    if (threadsDeprecated != null) { // 检查已弃用的线程数选项是否被设置
      maxThreads = threadsDeprecated; // 将弃用的线程数值赋给新的 maxThreads 选项，保持功能一致
    }
    if (logSuccessRecordsDeprecated) { // 检查已弃用的成功记录日志选项是否被启用
      enableLogSuccessRecords = true; // 将弃用的日志记录状态赋给新的 enableLogSuccessRecords 选项，保持功能一致
    }
  }
}
