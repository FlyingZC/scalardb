package com.scalar.db.dataloader.cli.command.dataexport; // 定义数据导出命令的包路径，属于data-loader CLI工具中的数据导出模块

import static com.scalar.db.dataloader.cli.util.CommandLineInputUtils.validateDeprecatedOptionPair; // 导入验证已废弃选项配对的静态工具方法
import static com.scalar.db.dataloader.cli.util.CommandLineInputUtils.validatePositiveValue; // 导入验证正数值的静态工具方法
import static java.nio.file.StandardOpenOption.APPEND; // 导入文件打开选项：追加模式
import static java.nio.file.StandardOpenOption.CREATE; // 导入文件打开选项：创建模式

import com.scalar.db.api.DistributedTransactionAdmin; // 导入ScalarDB分布式事务管理器接口，用于管理表元数据
import com.scalar.db.api.DistributedTransactionManager; // 导入ScalarDB分布式事务管理器接口，用于执行数据扫描操作
import com.scalar.db.api.TableMetadata; // 导入ScalarDB表元数据接口，包含表的分区键、聚类键和列定义
import com.scalar.db.dataloader.cli.exception.DirectoryValidationException; // 导入目录验证异常类
import com.scalar.db.dataloader.cli.util.DirectoryUtils; // 导入目录工具类，用于验证和创建目录
import com.scalar.db.dataloader.cli.util.FileUtils; // 导入文件工具类，用于验证文件路径
import com.scalar.db.dataloader.cli.util.InvalidFilePathException; // 导入无效文件路径异常类
import com.scalar.db.dataloader.core.ColumnKeyValue; // 导入列键值类，表示分区键或聚类键的值
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误枚举，定义各种错误类型
import com.scalar.db.dataloader.core.FileFormat; // 导入文件格式枚举，支持CSV、JSON、JSONL等格式
import com.scalar.db.dataloader.core.ScanRange; // 导入扫描范围类，定义扫描的起始键和结束键
import com.scalar.db.dataloader.core.dataexport.CsvExportManager; // 导入CSV导出管理器，负责将数据导出为CSV格式
import com.scalar.db.dataloader.core.dataexport.ExportManager; // 导入导出管理器接口，定义数据导出的核心行为
import com.scalar.db.dataloader.core.dataexport.ExportOptions; // 导入导出选项类，封装导出操作的所有配置参数
import com.scalar.db.dataloader.core.dataexport.JsonExportManager; // 导入JSON导出管理器，负责将数据导出为JSON格式
import com.scalar.db.dataloader.core.dataexport.JsonLineExportManager; // 导入JSONL导出管理器，负责将数据导出为JSON Lines格式
import com.scalar.db.dataloader.core.dataexport.producer.ProducerTaskFactory; // 导入生产者任务工厂，用于创建数据扫描和写入任务
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao; // 导入ScalarDB数据访问对象，封装与ScalarDB的交互逻辑
import com.scalar.db.dataloader.core.exception.ColumnParsingException; // 导入列解析异常类
import com.scalar.db.dataloader.core.exception.KeyParsingException; // 导入键解析异常类
import com.scalar.db.dataloader.core.tablemetadata.TableMetadataException; // 导入表元数据异常类
import com.scalar.db.dataloader.core.tablemetadata.TableMetadataService; // 导入表元数据服务类，用于获取表的元数据信息
import com.scalar.db.dataloader.core.util.KeyUtils; // 导入键工具类，用于解析和构建ScalarDB的键对象
import com.scalar.db.io.Key; // 导入ScalarDB键类，表示分区键或聚类键
import com.scalar.db.service.TransactionFactory; // 导入事务工厂类，用于创建事务管理器和事务管理接口
import java.io.BufferedWriter; // 导入缓冲写入器，用于高效写入文件
import java.nio.charset.Charset; // 导入字符集类，用于指定文件编码
import java.nio.file.Files; // 导入文件操作工具类，用于创建和写入文件
import java.nio.file.Paths; // 导入路径类，用于构建文件路径
import java.util.List; // 导入列表接口，用于存储键值列表
import java.util.Objects; // 导入对象工具类，用于对象比较
import java.util.concurrent.Callable; // 导入可调用接口，用于支持异步任务执行
import org.apache.commons.lang3.StringUtils; // 导入字符串工具类，用于字符串判空和操作
import org.slf4j.Logger; // 导入日志接口，用于记录日志
import org.slf4j.LoggerFactory; // 导入日志工厂类，用于创建日志记录器
import picocli.CommandLine; // 导入picocli命令行框架，用于解析命令行参数
import picocli.CommandLine.Model.CommandSpec; // 导入命令规范模型，用于访问命令行解析结果
import picocli.CommandLine.Spec; // 导入规范注解，用于注入CommandSpec对象

@CommandLine.Command(name = "export", description = "export data from a ScalarDB table") // 使用picocli注解定义命令名称和描述，这是CLI工具的入口点
public class ExportCommand extends ExportCommandOptions implements Callable<Integer> { // 定义导出命令类，继承导出命令选项类并实现Callable接口以支持命令行调用

  private static final Logger logger = LoggerFactory.getLogger(ExportCommand.class); // 创建日志记录器，用于记录导出过程中的信息和错误

  @Spec CommandSpec spec; // 注入picocli的命令规范对象，用于访问命令行解析结果和参数

  @Override // 重写Callable接口的call方法，定义命令执行的主逻辑
  public Integer call() throws Exception { // 命令执行入口，返回0表示成功，非0表示失败
    validateDeprecatedOptions(); // 验证用户是否同时使用了已废弃的选项和新选项，避免配置冲突
    applyDeprecatedOptions(); // 应用已废弃选项的兼容处理逻辑，确保向后兼容性
    warnAboutIgnoredDeprecatedOptions(); // 对已完全废弃的选项发出警告，提示用户更新配置
    String scalarDbPropertiesFilePath = getScalarDbPropertiesFilePath(); // 获取ScalarDB配置文件的绝对路径，用于连接数据库

    try { // 开始执行导出操作的主逻辑
      validateOutputDirectory(); // 验证输出目录是否存在或可创建，确保有写入权限
      FileUtils.validateFilePath(scalarDbPropertiesFilePath); // 验证配置文件路径是否有效，确保文件存在
      validatePositiveValue( // 验证数据块大小参数是否为正数，确保配置合理
          spec.commandLine(), dataChunkSize, DataLoaderError.INVALID_DATA_CHUNK_SIZE); // 传入命令行对象、参数值和错误类型
      if (maxThreads != null) { // 如果用户显式指定了最大线程数
        validatePositiveValue(spec.commandLine(), maxThreads, DataLoaderError.INVALID_MAX_THREADS); // 验证线程数是否为正数
      } else { // 如果用户未指定线程数
        maxThreads = Runtime.getRuntime().availableProcessors(); // 使用当前系统的可用处理器核心数作为默认值
      }

      TransactionFactory transactionFactory = TransactionFactory.create(scalarDbPropertiesFilePath); // 根据配置文件创建事务工厂，用于初始化ScalarDB连接
      TableMetadata tableMetadata; // 声明表元数据变量，用于存储表的结构信息
      try (DistributedTransactionAdmin admin = transactionFactory.getTransactionAdmin()) { // 创建分布式事务管理器并使用try-with-resources确保资源释放
        TableMetadataService metaDataService = new TableMetadataService(admin); // 创建表元数据服务，用于查询表结构
        tableMetadata = metaDataService.getTableMetadata(namespace, table); // 根据命名空间和表名获取表的完整元数据，包括分区键、聚类键和列定义
      }
      ScalarDbDao scalarDbDao = new ScalarDbDao(); // 创建ScalarDB数据访问对象，用于执行实际的数据库操作

      ExportManager exportManager = // 创建导出管理器，负责协调整个导出流程
          createExportManager(transactionFactory, scalarDbDao, outputFormat); // 根据事务工厂、DAO和文件格式创建对应的导出管理器实例

      Key partitionKey = // 构建分区键对象，用于定位特定的数据分区
          partitionKeyValue != null ? getKeysFromList(partitionKeyValue, tableMetadata) : null; // 如果用户指定了分区键值，则解析为Key对象，否则为null表示导出所有分区
      Key scanStartKey = // 构建扫描起始键对象，用于定义扫描范围的起点
          scanStartKeyValue != null // 如果用户指定了扫描起始键值
              ? getKey(scanStartKeyValue, namespace, table, tableMetadata) // 则解析为Key对象
              : null; // 否则为null表示从表开头开始扫描
      Key scanEndKey = // 构建扫描结束键对象，用于定义扫描范围的终点
          scanEndKeyValue != null ? getKey(scanEndKeyValue, namespace, table, tableMetadata) : null; // 如果用户指定了扫描结束键值，则解析为Key对象，否则为null表示扫描到表末尾

      ScanRange scanRange = // 创建扫描范围对象，定义数据扫描的边界和包含关系
          new ScanRange(scanStartKey, scanEndKey, scanStartInclusive, scanEndInclusive); // 使用起始键、结束键和包含标志构建扫描范围
      ExportOptions exportOptions = buildExportOptions(partitionKey, scanRange); // 构建导出选项对象，封装所有导出配置参数

      String filePath = // 生成输出文件的完整路径
          getOutputAbsoluteFilePath( // 调用方法获取绝对路径
              outputDirectory, outputFileName, exportOptions.getOutputFileFormat()); // 传入输出目录、文件名和文件格式
      logger.info("Exporting data to file: {}", filePath); // 记录导出目标文件路径的信息日志

      try (BufferedWriter writer = // 创建缓冲写入器，用于高效写入文件内容
          Files.newBufferedWriter(Paths.get(filePath), Charset.defaultCharset(), CREATE, APPEND)) { // 使用默认字符集、创建和追加模式打开文件
        exportManager.startExport(exportOptions, tableMetadata, writer); // 启动导出流程，根据选项和元数据将数据写入文件
      }

    } catch (DirectoryValidationException e) { // 捕获目录验证异常
      logger.error("Invalid output directory path: {}", outputDirectory); // 记录错误日志，提示输出目录路径无效
      return 1; // 返回错误码1表示导出失败
    } catch (InvalidFilePathException e) { // 捕获无效文件路径异常
      logger.error( // 记录错误日志
          "The ScalarDB connection settings file path is invalid or the file is missing: {}", // 提示配置文件路径无效或文件不存在
          scalarDbPropertiesFilePath); // 输出配置文件路径
      return 1; // 返回错误码1表示导出失败
    } catch (TableMetadataException e) { // 捕获表元数据异常
      logger.error("Failed to retrieve table metadata: {}", e.getMessage()); // 记录错误日志，提示获取表元数据失败
      return 1; // 返回错误码1表示导出失败
    }
    return 0; // 返回0表示导出成功完成
  }

  /** // 这是一个已有的JavaDoc注释，保持不变
   * Validates that deprecated and new options are not both specified. // 验证已废弃选项和新选项没有被同时指定
   * // 验证已废弃选项和新选项没有被同时指定
   * @throws CommandLine.ParameterException if both old and new options are specified // 如果同时指定了旧选项和新选项则抛出参数异常
   */
  private void validateDeprecatedOptions() { // 验证已废弃选项的方法，确保用户不会同时使用新旧选项
    validateDeprecatedOptionPair( // 验证已废弃的起始独占选项和新的起始包含选项不能同时使用
        spec.commandLine(), // 传入命令行解析结果
        DEPRECATED_START_EXCLUSIVE_OPTION, // 已废弃的起始独占选项名称
        START_INCLUSIVE_OPTION, // 新的起始包含选项名称
        START_INCLUSIVE_OPTION_SHORT); // 新的起始包含选项短名称
    validateDeprecatedOptionPair( // 验证已废弃的结束独占选项和新的结束包含选项不能同时使用
        spec.commandLine(), // 传入命令行解析结果
        DEPRECATED_END_EXCLUSIVE_OPTION, // 已废弃的结束独占选项名称
        END_INCLUSIVE_OPTION, // 新的结束包含选项名称
        END_INCLUSIVE_OPTION_SHORT); // 新的结束包含选项短名称
    validateDeprecatedOptionPair( // 验证已废弃的线程选项和新的最大线程选项不能同时使用
        spec.commandLine(), // 传入命令行解析结果
        DEPRECATED_THREADS_OPTION, // 已废弃的线程选项名称
        MAX_THREADS_OPTION, // 新的最大线程选项名称
        MAX_THREADS_OPTION_SHORT); // 新的最大线程选项短名称
  }

  /** Warns about deprecated options that are no longer used and have been completely ignored. */ // 对已完全废弃且不再使用的选项发出警告
  private void warnAboutIgnoredDeprecatedOptions() { // 警告已完全废弃选项的方法，提示用户更新配置
    CommandLine.ParseResult parseResult = spec.commandLine().getParseResult(); // 获取命令行解析结果，用于检查用户是否使用了特定选项
    boolean hasIncludeMetadata = // 检查用户是否使用了已废弃的包含元数据选项
        parseResult.hasMatchedOption(DEPRECATED_INCLUDE_METADATA_OPTION) // 检查长选项是否被使用
            || parseResult.hasMatchedOption(DEPRECATED_INCLUDE_METADATA_OPTION_SHORT); // 或短选项是否被使用

    if (hasIncludeMetadata) { // 如果用户使用了已废弃的包含元数据选项
      CommandLine.Help.Ansi ansi = CommandLine.Help.Ansi.AUTO; // 创建ANSI对象，用于生成带颜色的警告输出
      String warning = // 构建警告消息字符串
          ansi.string( // 使用ANSI格式化字符串
              "@|bold,yellow The " // 开始黄色粗体文本
                  + DEPRECATED_INCLUDE_METADATA_OPTION // 输出已废弃的选项名称
                  + " option is deprecated and no longer has any effect. " // 提示该选项已废弃且不再生效
                  + "Use the 'scalar.db.consensus_commit.include_metadata.enabled' configuration property " // 指导用户使用配置文件中的属性
                  + "in your ScalarDB properties file to control whether transaction metadata is included in scan operations.|@"); // 说明该属性用于控制扫描操作是否包含事务元数据

      logger.warn(warning); // 记录警告日志，输出格式化的警告消息
    }
  }

  private String getScalarDbPropertiesFilePath() { // 获取ScalarDB配置文件路径的方法
    if (StringUtils.isBlank(configFilePath)) { // 如果配置文件路径为空或空白
      throw new IllegalArgumentException(DataLoaderError.CONFIG_FILE_PATH_BLANK.buildMessage()); // 抛出非法参数异常，提示配置文件路径不能为空
    }
    return Objects.equals(configFilePath, DEFAULT_CONFIG_FILE_NAME) // 如果配置文件路径等于默认文件名
        ? Paths.get("").toAbsolutePath().resolve(DEFAULT_CONFIG_FILE_NAME).toString() // 则在当前工作目录下查找该文件
        : configFilePath; // 否则直接使用用户指定的路径
  }

  private void validateOutputDirectory() throws DirectoryValidationException { // 验证输出目录的方法
    if (StringUtils.isBlank(outputDirectory)) { // 如果输出目录为空或空白
      DirectoryUtils.validateWorkingDirectory(); // 验证当前工作目录是否可写
    } else { // 如果用户指定了输出目录
      DirectoryUtils.validateOrCreateTargetDirectory(outputDirectory); // 验证目录是否存在并可写，不存在则创建
    }
  }

  private ExportManager createExportManager( // 创建导出管理器的方法，根据文件格式返回对应的实现类
      TransactionFactory transactionFactory, ScalarDbDao scalarDbDao, FileFormat fileFormat) { // 接收事务工厂、DAO和文件格式作为参数
    ProducerTaskFactory taskFactory = new ProducerTaskFactory(delimiter, prettyPrintJson); // 创建生产者任务工厂，用于生成数据扫描和写入任务
    DistributedTransactionManager manager = transactionFactory.getTransactionManager(); // 从事务工厂获取分布式事务管理器，用于执行数据扫描
    switch (fileFormat) { // 根据文件格式选择对应的导出管理器
      case JSON: // 如果是JSON格式
        return new JsonExportManager(manager, scalarDbDao, taskFactory); // 返回JSON导出管理器实例
      case JSONL: // 如果是JSON Lines格式
        return new JsonLineExportManager(manager, scalarDbDao, taskFactory); // 返回JSONL导出管理器实例
      case CSV: // 如果是CSV格式
        return new CsvExportManager(manager, scalarDbDao, taskFactory); // 返回CSV导出管理器实例
      default: // 如果是未知格式
        throw new AssertionError("Invalid file format" + fileFormat); // 抛出断言错误，提示无效的文件格式
    }
  }

  private ExportOptions buildExportOptions(Key partitionKey, ScanRange scanRange) { // 构建导出选项对象的方法，封装所有导出配置参数
    ExportOptions.ExportOptionsBuilder builder = // 创建导出选项构建器，使用建造者模式构建复杂对象
        ExportOptions.builder(namespace, table, partitionKey, outputFormat) // 使用命名空间、表名、分区键和输出格式初始化构建器
            .sortOrders(sortOrders) // 设置排序规则
            .excludeHeaderRow(excludeHeader) // 设置是否排除表头行
            .delimiter(delimiter) // 设置字段分隔符
            .limit(limit) // 设置导出记录数限制
            .maxThreadCount(maxThreads) // 设置最大线程数
            .dataChunkSize(dataChunkSize) // 设置数据块大小
            .prettyPrintJson(prettyPrintJson) // 设置JSON是否美化打印
            .scanRange(scanRange); // 设置扫描范围

    if (projectionColumns != null) { // 如果用户指定了投影列（只导出指定列）
      builder.projectionColumns(projectionColumns); // 将投影列添加到构建器中
    }

    return builder.build(); // 构建并返回导出选项对象
  }

  private String getOutputAbsoluteFilePath( // 生成输出文件绝对路径的方法
      String outputDirectory, String outputFileName, FileFormat outputFormat) { // 接收输出目录、文件名和文件格式作为参数
    String fileName = // 生成输出文件名
        StringUtils.isBlank(outputFileName) // 如果用户未指定文件名
            ? String.format( // 则使用默认命名格式
                "export.%s.%s.%s.%s", // 格式：export.命名空间.表名.时间戳.格式
                namespace, table, System.nanoTime(), outputFormat.toString().toLowerCase()) // 使用纳秒时间戳确保文件名唯一
            : outputFileName; // 否则使用用户指定的文件名

    if (StringUtils.isBlank(outputDirectory)) { // 如果输出目录为空或空白
      return Paths.get("").toAbsolutePath().resolve(fileName).toAbsolutePath().toString(); // 在当前工作目录下生成文件路径
    } else { // 如果用户指定了输出目录
      return Paths.get(outputDirectory).resolve(fileName).toAbsolutePath().toString(); // 在指定目录下生成文件路径
    }
  }

  /** // 这是一个已有的JavaDoc注释，保持不变
   * Convert ColumnKeyValue list to a key // 将列键值列表转换为键对象
   * // 将列键值列表转换为键对象
   * @param keyValueList key value list // 键值列表参数
   * @param tableMetadata table metadata // 表元数据参数
   * @return key // 返回键对象
   * @throws ColumnParsingException if any error occur during parsing column value // 如果解析列值时发生错误则抛出列解析异常
   */
  private Key getKeysFromList(List<ColumnKeyValue> keyValueList, TableMetadata tableMetadata) // 将列键值列表转换为键对象的方法
      throws ColumnParsingException { // 可能抛出列解析异常
    return KeyUtils.parseMultipleKeyValues(keyValueList, tableMetadata); // 调用键工具类的解析方法，将多个键值转换为Key对象
  }

  /** // 这是一个已有的JavaDoc注释，保持不变
   * Convert ColumnKeyValue to a key // 将列键值转换为键对象
   * // 将列键值转换为键对象
   * @param keyValue key value // 键值参数
   * @param tableMetadata table metadata // 表元数据参数
   * @return key // 返回键对象
   * @throws KeyParsingException if any error occur during decoding key // 如果解码键时发生错误则抛出键解析异常
   */
  private Key getKey( // 将列键值转换为键对象的方法
      ColumnKeyValue keyValue, String namespace, String table, TableMetadata tableMetadata) // 接收键值、命名空间、表名和表元数据作为参数
      throws KeyParsingException { // 可能抛出键解析异常
    return KeyUtils.parseKeyValue(keyValue, namespace, table, tableMetadata); // 调用键工具类的解析方法，将单个键值转换为Key对象
  }
} // 类定义结束