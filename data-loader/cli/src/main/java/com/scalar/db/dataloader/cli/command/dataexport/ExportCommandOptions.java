package com.scalar.db.dataloader.cli.command.dataexport;

import com.scalar.db.api.Scan;
import com.scalar.db.dataloader.core.ColumnKeyValue;
import com.scalar.db.dataloader.core.FileFormat;
import java.util.ArrayList;
import java.util.List;
import picocli.CommandLine;

public class ExportCommandOptions { // 数据导出命令选项类，封装了所有导出操作所需的命令行参数配置，使用Picocli框架进行参数解析

  protected static final String DEFAULT_CONFIG_FILE_NAME = "scalardb.properties"; // 默认配置文件名常量，用于指定ScalarDB配置文件的默认路径
  public static final String START_INCLUSIVE_OPTION = "--start-inclusive"; // 起始键包含性选项的长名称常量
  public static final String START_INCLUSIVE_OPTION_SHORT = "-si"; // 起始键包含性选项的短名称常量
  public static final String DEPRECATED_START_EXCLUSIVE_OPTION = "--start-exclusive"; // 已废弃的起始键排他性选项常量，用于向后兼容
  public static final String END_INCLUSIVE_OPTION = "--end-inclusive"; // 结束键包含性选项的长名称常量
  public static final String END_INCLUSIVE_OPTION_SHORT = "-ei"; // 结束键包含性选项的短名称常量
  public static final String DEPRECATED_END_EXCLUSIVE_OPTION = "--end-exclusive"; // 已废弃的结束键排他性选项常量，用于向后兼容
  public static final String MAX_THREADS_OPTION = "--max-threads"; // 最大线程数选项的长名称常量
  public static final String MAX_THREADS_OPTION_SHORT = "-mt"; // 最大线程数选项的短名称常量
  public static final String DEPRECATED_THREADS_OPTION = "--threads"; // 已废弃的线程数选项常量，用于向后兼容
  public static final String DEPRECATED_INCLUDE_METADATA_OPTION = "--include-metadata"; // 已废弃的包含元数据选项长名称常量
  public static final String DEPRECATED_INCLUDE_METADATA_OPTION_SHORT = "-m"; // 已废弃的包含元数据选项短名称常量

  @CommandLine.Option(
      names = {"--config", "-c"},
      paramLabel = "<CONFIG_FILE>",
      description = "Path to the ScalarDB configuration file (default: scalardb.properties)",
      defaultValue = DEFAULT_CONFIG_FILE_NAME)
  protected String configFilePath; // ScalarDB配置文件路径，默认为scalardb.properties，用于初始化数据库连接

  @CommandLine.Option(
      names = {"--namespace", "-ns"},
      paramLabel = "<NAMESPACE>",
      required = true,
      description = "ScalarDB namespace containing the table to export data from")
  protected String namespace; // ScalarDB命名空间，必填参数，指定要导出数据所在的命名空间

  @CommandLine.Option(
      names = {"--table", "-t"},
      paramLabel = "<TABLE>",
      required = true,
      description = "Name of the ScalarDB table to export data from")
  protected String table; // ScalarDB表名，必填参数，指定要导出数据的目标表

  @CommandLine.Option(
      names = {"--output-file", "-o"},
      paramLabel = "<FILE_NAME>",
      description =
          "Name of the output file for the exported data (default: export.<namespace>.<table>.<timestamp>.<format>)")
  protected String outputFileName; // 输出文件名，可选参数，默认格式为export.<namespace>.<table>.<timestamp>.<format>

  @CommandLine.Option(
      names = {"--output-dir", "-d"},
      paramLabel = "<DIRECTORY>",
      description =
          "Directory where the exported file should be saved (default: current directory)")
  protected String outputDirectory; // 输出目录，可选参数，默认为当前目录，指定导出文件的保存位置

  @CommandLine.Option(
      names = {"--partition-key", "-pk"},
      paramLabel = "<KEY=VALUE>",
      description = "ScalarDB partition key and value in the format 'key=value'",
      converter = MultiColumnKeyValueConverter.class)
  protected List<ColumnKeyValue> partitionKeyValue; // 分区键值列表，用于指定导出数据的分区范围，格式为key=value

  @CommandLine.Option(
      names = {"--format", "-fmt"},
      paramLabel = "<FORMAT>",
      description = "Format of the exported data file (json, csv, jsonl) (default: json)",
      defaultValue = "json")
  protected FileFormat outputFormat; // 输出文件格式，支持json、csv、jsonl三种格式，默认为json

  /**
   * @deprecated As of release 3.17.0 This option is no longer used and will be removed in release
   *     4.0.0. The option is not fully removed as users who might already have their scripts or
   *     commands pre-set might pass the argument and when passed if not supported, picocli will
   *     throw an error. We want to avoid that and instead just show a warning.
   */
  @Deprecated
  @CommandLine.Option(
      names = {"--include-metadata", "-m"},
      description =
          "Deprecated: This option is no longer used. Please use scalar.db.consensus_commit.include_metadata.enabled to control whether transaction metadata is included in scan operations.",
      defaultValue = "false",
      hidden = true)
  protected boolean includeTransactionMetadata; // 已废弃的事务元数据包含标志，现在应使用配置文件中的scalar.db.consensus_commit.include_metadata.enabled来控制

  @CommandLine.Option(
      names = {"--max-threads", "-mt"},
      paramLabel = "<MAX_THREADS>",
      description =
          "Maximum number of threads to use for parallel processing (default: number of available processors)")
  protected Integer maxThreads; // 最大线程数，用于并行处理导出数据，默认为可用处理器数量

  /**
   * @deprecated As of release 3.17.0. Will be removed in release 4.0.0. Use --max-threads instead
   */
  @Deprecated
  @CommandLine.Option(
      names = {DEPRECATED_THREADS_OPTION},
      paramLabel = "<THREADS>",
      description = "Deprecated: Use --max-threads instead",
      hidden = true)
  protected Integer threadsDeprecated; // 已废弃的线程数选项，将被maxThreads替代，保留用于向后兼容

  @CommandLine.Option(
      names = {"--start-key", "-sk"},
      paramLabel = "<KEY=VALUE>",
      description = "Clustering key and value to mark the start of the scan (inclusive)",
      converter = SingleColumnKeyValueConverter.class)
  protected ColumnKeyValue scanStartKeyValue; // 扫描起始键值，用于标记扫描的起始位置，包含该键

  @CommandLine.Option(
      names = {"--start-inclusive", "-si"},
      description = "Make the start key inclusive (default: true)",
      defaultValue = "true")
  // TODO: test that -si false, works
  protected boolean scanStartInclusive; // 起始键包含性标志，默认为true，表示扫描包含起始键

  /**
   * @deprecated As of release 3.17.0. Will be removed in release 4.0.0. Use --start-inclusive
   *     instead (inverted logic).
   */
  @CommandLine.Option(
      names = {DEPRECATED_START_EXCLUSIVE_OPTION},
      description = "Deprecated: Use --start-inclusive instead (inverted logic)",
      hidden = true)
  @Deprecated
  protected Boolean startExclusiveDeprecated; // 已废弃的起始键排他性标志，逻辑与scanStartInclusive相反，保留用于向后兼容

  @CommandLine.Option(
      names = {"--end-key", "-ek"},
      paramLabel = "<KEY=VALUE>",
      description = "Clustering key and value to mark the end of the scan (inclusive)",
      converter = SingleColumnKeyValueConverter.class)
  protected ColumnKeyValue scanEndKeyValue; // 扫描结束键值，用于标记扫描的结束位置，包含该键

  @CommandLine.Option(
      names = {"--end-inclusive", "-ei"},
      description = "Make the end key inclusive (default: true)",
      defaultValue = "true")
  protected boolean scanEndInclusive; // 结束键包含性标志，默认为true，表示扫描包含结束键

  /**
   * @deprecated As of release 3.17.0. Will be removed in release 4.0.0. Use --end-inclusive instead
   *     (inverted logic).
   */
  @CommandLine.Option(
      names = {DEPRECATED_END_EXCLUSIVE_OPTION},
      description = "Deprecated: Use --end-inclusive instead (inverted logic)",
      hidden = true)
  @Deprecated
  protected Boolean endExclusiveDeprecated; // 已废弃的结束键排他性标志，逻辑与scanEndInclusive相反，保留用于向后兼容

  @CommandLine.Option(
      names = {"--sort-by", "-s"},
      paramLabel = "<SORT_ORDER>",
      description = "Clustering key sorting order (asc, desc)",
      converter = ScanOrderingConverter.class)
  protected List<Scan.Ordering> sortOrders = new ArrayList<>(); // 聚类键排序顺序列表，支持asc升序和desc降序，默认为空列表

  @CommandLine.Option(
      names = {"--projection", "-p"},
      paramLabel = "<COLUMN>",
      description = "Columns to include in the export (comma-separated)",
      split = ",")
  protected List<String> projectionColumns; // 投影列列表，指定要导出的列，用逗号分隔，为空则导出所有列

  @CommandLine.Option(
      names = {"--limit", "-l"},
      paramLabel = "<LIMIT>",
      description = "Maximum number of rows to export")
  protected int limit; // 导出行数限制，指定最多导出的行数，用于控制导出数据量

  @CommandLine.Option(
      names = {"--delimiter"},
      paramLabel = "<DELIMITER>",
      defaultValue = ",",
      description = "Delimiter character for CSV files (default: comma)")
  protected String delimiter; // CSV文件分隔符，默认为逗号，用于自定义CSV文件的列分隔符

  @CommandLine.Option(
      names = {"--no-header", "-nh"},
      description = "Exclude header row in CSV files (default: false)",
      defaultValue = "false")
  protected boolean excludeHeader; // 排除CSV文件标题行标志，默认为false，表示包含标题行

  @CommandLine.Option(
      names = {"--pretty-print", "-pp"},
      description = "Pretty-print JSON output (default: false)",
      defaultValue = "false")
  protected boolean prettyPrintJson; // JSON格式化输出标志，默认为false，表示不进行格式化，设为true则美化JSON输出

  @CommandLine.Option(
      names = {"--data-chunk-size", "-dcs"},
      description = "Size of the data chunk to process in a single task (default: 200)",
      defaultValue = "200")
  protected int dataChunkSize; // 数据块大小，指定单个任务处理的数据块大小，默认为200，用于优化并行处理性能

  /**
   * Applies deprecated option values if they are set.
   *
   * <p>This method is called AFTER validateDeprecatedOptions(), so we are guaranteed that both the
   * deprecated and new options were not specified together. If we reach this point, only the
   * deprecated option was provided by the user.
   */
  public void applyDeprecatedOptions() { // 应用已废弃选项的值，将旧选项的值转换为新选项的值，确保向后兼容性
    // If the deprecated option is set, use its value (inverted logic)
    if (startExclusiveDeprecated != null) { // 检查废弃的起始键排他性选项是否被设置
      scanStartInclusive = !startExclusiveDeprecated; // 将排他性标志取反后赋值给包含性标志，实现逻辑转换
    }

    // If the deprecated option is set, use its value (inverted logic)
    if (endExclusiveDeprecated != null) { // 检查废弃的结束键排他性选项是否被设置
      scanEndInclusive = !endExclusiveDeprecated; // 将排他性标志取反后赋值给包含性标志，实现逻辑转换
    }

    // If the deprecated option is set, use its value
    if (threadsDeprecated != null) { // 检查废弃的线程数选项是否被设置
      maxThreads = threadsDeprecated; // 将废弃的线程数值直接赋值给新的线程数变量
    }
  }
}
