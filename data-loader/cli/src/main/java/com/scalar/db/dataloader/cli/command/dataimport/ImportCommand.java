package com.scalar.db.dataloader.cli.command.dataimport; // 数据导入命令所在的包路径

import static com.scalar.db.dataloader.cli.util.CommandLineInputUtils.validateDeprecatedOptionPair; // 静态导入：验证已弃用选项配对的工具方法
import static com.scalar.db.dataloader.cli.util.CommandLineInputUtils.validatePositiveValue; // 静态导入：验证正数值的工具方法

import com.fasterxml.jackson.databind.ObjectMapper; // Jackson库的对象映射器，用于JSON解析
import com.scalar.db.api.DistributedTransaction; // ScalarDB分布式事务接口
import com.scalar.db.api.DistributedTransactionAdmin; // ScalarDB分布式事务管理接口
import com.scalar.db.api.TableMetadata; // ScalarDB表元数据接口
import com.scalar.db.dataloader.cli.ScalarDbMode; // ScalarDB模式枚举（存储模式或事务模式）
import com.scalar.db.dataloader.core.DataLoaderError; // 数据加载器错误枚举
import com.scalar.db.dataloader.core.FileFormat; // 文件格式枚举（CSV、JSON等）
import com.scalar.db.dataloader.core.TransactionMode; // 事务模式枚举
import com.scalar.db.dataloader.core.dataimport.ImportManager; // 数据导入管理器，负责执行导入流程
import com.scalar.db.dataloader.core.dataimport.ImportOptions; // 数据导入选项配置类
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFile; // 控制文件类，定义导入配置
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTable; // 控制文件中的表配置类
import com.scalar.db.dataloader.core.dataimport.log.ImportLoggerConfig; // 导入日志配置类
import com.scalar.db.dataloader.core.dataimport.log.LogMode; // 日志模式枚举
import com.scalar.db.dataloader.core.dataimport.log.SingleFileImportLogger; // 单文件导入日志记录器
import com.scalar.db.dataloader.core.dataimport.log.SplitByDataChunkImportLogger; // 按数据块分割的导入日志记录器
import com.scalar.db.dataloader.core.dataimport.log.writer.DefaultLogWriterFactory; // 默认日志写入器工厂
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriterFactory; // 日志写入器工厂接口
import com.scalar.db.dataloader.core.dataimport.processor.DefaultImportProcessorFactory; // 默认导入处理器工厂
import com.scalar.db.dataloader.core.dataimport.processor.ImportProcessorFactory; // 导入处理器工厂接口
import com.scalar.db.dataloader.core.tablemetadata.TableMetadataException; // 表元数据异常
import com.scalar.db.dataloader.core.tablemetadata.TableMetadataService; // 表元数据服务
import com.scalar.db.dataloader.core.util.TableMetadataUtil; // 表元数据工具类
import com.scalar.db.service.TransactionFactory; // ScalarDB事务工厂
import java.io.BufferedReader; // 缓冲读取器，用于高效读取文本文件
import java.io.File; // 文件类
import java.io.IOException; // IO异常
import java.nio.charset.Charset; // 字符集类
import java.nio.file.Files; // 文件操作工具类
import java.nio.file.Path; // 路径类
import java.nio.file.Paths; // 路径工具类
import java.util.HashMap; // HashMap集合类
import java.util.Map; // Map接口
import java.util.Optional; // Optional容器类，用于可能为空的值
import java.util.concurrent.Callable; // Callable接口，用于可返回结果的任务
import org.apache.commons.lang3.StringUtils; // Apache Commons字符串工具类
import picocli.CommandLine; // PicoCli命令行框架
import picocli.CommandLine.Model.CommandSpec; // PicoCli命令规范模型
import picocli.CommandLine.ParameterException; // PicoCli参数异常
import picocli.CommandLine.Spec; // PicoCli规范注解

@SuppressWarnings("deprecation") // 抑制弃用警告，因为使用了已弃用的选项
@CommandLine.Command(name = "import", description = "Import data into a ScalarDB table") // 定义命令行命令：import，用于将数据导入ScalarDB表
public class ImportCommand extends ImportCommandOptions implements Callable<Integer> { // 数据导入命令类，继承选项类并实现Callable接口以支持命令执行

  /** Spec injected by PicoCli */ // PicoCli注入的命令规范
  @Spec CommandSpec spec; // PicoCli命令规范对象，用于访问命令行参数和抛出参数异常

  @Override // 重写Callable接口的call方法
  public Integer call() throws Exception { // 命令执行的主入口方法
    validateDeprecatedOptions(); // 验证已弃用的选项配置
    applyDeprecatedOptions(); // 应用已弃用选项的兼容性处理
    validateImportTarget(controlFilePath, namespace, tableName); // 验证导入目标（控制文件或命名空间/表名）
    validateLogDirectory(logDirectory); // 验证日志目录的有效性和可写性
    validatePositiveValue( // 验证数据块大小为正数
        spec.commandLine(), dataChunkSize, DataLoaderError.INVALID_DATA_CHUNK_SIZE);
    validatePositiveValue( // 验证事务批处理大小为正数
        spec.commandLine(), transactionSize, DataLoaderError.INVALID_TRANSACTION_SIZE);
    // Only validate the argument when provided by the user, if not set a default // 仅在用户提供参数时验证，否则设置默认值
    if (maxThreads != null) { // 如果用户指定了最大线程数
      validatePositiveValue(spec.commandLine(), maxThreads, DataLoaderError.INVALID_MAX_THREADS); // 验证最大线程数为正数
    } else { // 如果用户未指定
      maxThreads = Runtime.getRuntime().availableProcessors(); // 设置为系统可用处理器数量
    }
    validatePositiveValue( // 验证数据块队列大小为正数
        spec.commandLine(), dataChunkQueueSize, DataLoaderError.INVALID_DATA_CHUNK_QUEUE_SIZE);
    ControlFile controlFile = parseControlFileFromPath(controlFilePath).orElse(null); // 解析控制文件，如果路径为空则返回null
    ImportOptions importOptions = createImportOptions(controlFile); // 根据控制文件创建导入选项
    ImportLoggerConfig importLoggerConfig = // 创建导入日志配置
        ImportLoggerConfig.builder() // 使用构建器模式
            .logDirectoryPath(logDirectory) // 设置日志目录路径
            .isLogRawSourceRecordsEnabled(importOptions.isLogRawRecord()) // 设置是否记录原始源数据
            .isLogSuccessRecordsEnabled(importOptions.isLogSuccessRecords()) // 设置是否记录成功导入的记录
            .prettyPrint(prettyPrint) // 设置是否美化输出日志
            .build(); // 构建配置对象
    LogWriterFactory logWriterFactory = createLogWriterFactory(importLoggerConfig); // 创建日志写入器工厂
    File configFile = new File(configFilePath); // 创建配置文件对象
    TransactionFactory transactionFactory = TransactionFactory.create(configFile); // 根据配置文件创建事务工厂

    // Validate transaction mode configuration before proceeding // 在继续之前验证事务模式配置
    validateTransactionMode(transactionFactory); // 验证事务模式与配置的事务管理器是否兼容

    Map<String, TableMetadata> tableMetadataMap = // 创建表元数据映射，key为表的全限定名
        createTableMetadataMap(controlFile, namespace, tableName, transactionFactory); // 从控制文件或命名空间/表名获取元数据
    try (BufferedReader reader = // 创建缓冲读取器，用于读取源数据文件
        Files.newBufferedReader(Paths.get(sourceFilePath), Charset.defaultCharset())) { // 使用默认字符集打开文件
      ImportManager importManager = // 创建导入管理器
          createImportManager( // 调用工厂方法创建管理器
              importOptions, // 传入导入选项
              tableMetadataMap, // 传入表元数据映射
              reader, // 传入源数据读取器
              importLoggerConfig, // 传入日志配置
              logWriterFactory, // 传入日志写入器工厂
              transactionFactory); // 传入事务工厂
      importManager.startImport(); // 启动数据导入流程
    }
    return 0; // 返回成功状态码
  }

  /**
   * Create LogWriterFactory object // 创建日志写入器工厂对象
   *
   * @return LogWriterFactory object // 返回日志写入器工厂对象
   */
  private LogWriterFactory createLogWriterFactory(ImportLoggerConfig config) { // 创建日志写入器工厂的方法
    return new DefaultLogWriterFactory(config); // 返回默认日志写入器工厂实例
  }

  /**
   * Create TableMetadata Map from provided controlfile/ namespace, table name // 从提供的控制文件或命名空间/表名创建表元数据映射
   *
   * @param controlFile control file // 控制文件对象
   * @param namespace Namespace // 命名空间
   * @param tableName Single table name // 单个表名
   * @param transactionFactory transaction factory to use // 要使用的事务工厂
   * @return {@code Map<String, TableMetadata>} a table metadata map // 返回表元数据映射，key为表的全限定名
   * @throws ParameterException if one of the argument values is wrong // 如果参数值错误则抛出参数异常
   */
  private Map<String, TableMetadata> createTableMetadataMap( // 创建表元数据映射的私有方法
      ControlFile controlFile, // 控制文件参数
      String namespace, // 命名空间参数
      String tableName, // 表名参数
      TransactionFactory transactionFactory) // 事务工厂参数
      throws TableMetadataException { // 声明可能抛出表元数据异常
    try (DistributedTransactionAdmin transactionAdmin = transactionFactory.getTransactionAdmin()) { // 创建事务管理器并使用try-with-resources确保资源释放
      TableMetadataService tableMetadataService = new TableMetadataService(transactionAdmin); // 创建表元数据服务
      Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 初始化表元数据映射
      if (controlFile != null) { // 如果提供了控制文件
        for (ControlFileTable table : controlFile.getTables()) { // 遍历控制文件中定义的所有表
          tableMetadataMap.put( // 将表元数据放入映射
              TableMetadataUtil.getTableLookupKey(table.getNamespace(), table.getTable()), // 使用表的全限定名作为key
              tableMetadataService.getTableMetadata(table.getNamespace(), table.getTable())); // 从服务获取表元数据
        }
      } else { // 如果未提供控制文件
        tableMetadataMap.put( // 将单个表的元数据放入映射
            TableMetadataUtil.getTableLookupKey(namespace, tableName), // 使用表的全限定名作为key
            tableMetadataService.getTableMetadata(namespace, tableName)); // 从服务获取表元数据
      }
      return tableMetadataMap; // 返回表元数据映射
    }
  }

  /**
   * Converts CLI ScalarDbMode to core TransactionMode. // 将CLI的ScalarDbMode转换为核心TransactionMode
   *
   * @param scalarDbMode the ScalarDB mode from CLI // 来自CLI的ScalarDB模式
   * @return the corresponding TransactionMode for core // 返回对应的核心事务模式
   */
  private TransactionMode convertToTransactionMode(ScalarDbMode scalarDbMode) { // 模式转换方法
    switch (scalarDbMode) { // 根据不同的ScalarDB模式进行匹配
      case STORAGE: // 如果是存储模式
        return TransactionMode.SINGLE_CRUD; // 返回单CRUD事务模式
      case TRANSACTION: // 如果是事务模式
        return TransactionMode.CONSENSUS_COMMIT; // 返回共识提交事务模式
      default: // 未知模式
        throw new IllegalArgumentException("Unknown ScalarDbMode: " + scalarDbMode); // 抛出非法参数异常
    }
  }

  /**
   * Create ImportManager object from data // 从数据创建导入管理器对象
   *
   * @param importOptions import options // 导入选项
   * @param tableMetadataMap table metadata map // 表元数据映射
   * @param reader buffered reader with source data // 包含源数据的缓冲读取器
   * @param importLoggerConfig import logging config // 导入日志配置
   * @param logWriterFactory log writer factory object // 日志写入器工厂对象
   * @param transactionFactory transaction factory to use // 要使用的事务工厂
   * @return ImportManager object // 返回导入管理器对象
   */
  private ImportManager createImportManager( // 创建导入管理器的私有方法
      ImportOptions importOptions, // 导入选项参数
      Map<String, TableMetadata> tableMetadataMap, // 表元数据映射参数
      BufferedReader reader, // 源数据读取器参数
      ImportLoggerConfig importLoggerConfig, // 日志配置参数
      LogWriterFactory logWriterFactory, // 日志写入器工厂参数
      TransactionFactory transactionFactory) // 事务工厂参数
      throws IOException { // 声明可能抛出IO异常
    ImportProcessorFactory importProcessorFactory = new DefaultImportProcessorFactory(); // 创建默认导入处理器工厂
    TransactionMode transactionMode = convertToTransactionMode(scalarDbMode); // 将CLI模式转换为核心事务模式
    ImportManager importManager = // 创建导入管理器实例
        new ImportManager( // 调用导入管理器构造函数
            tableMetadataMap, // 传入表元数据映射
            reader, // 传入源数据读取器
            importOptions, // 传入导入选项
            importProcessorFactory, // 传入导入处理器工厂
            transactionMode, // 传入事务模式
            transactionFactory.getTransactionManager()); // 从事务工厂获取事务管理器
    if (importOptions.getLogMode().equals(LogMode.SPLIT_BY_DATA_CHUNK)) { // 如果日志模式是按数据块分割
      importManager.addListener( // 添加按数据块分割的日志监听器
          new SplitByDataChunkImportLogger(importLoggerConfig, logWriterFactory)); // 创建并添加分割日志记录器
    } else { // 否则使用单文件日志模式
      importManager.addListener(new SingleFileImportLogger(importLoggerConfig, logWriterFactory)); // 添加单文件日志记录器
    }
    return importManager; // 返回配置好的导入管理器
  }

  /**
   * Validate import targets // 验证导入目标
   *
   * @param controlFilePath control file path // 控制文件路径
   * @param namespace Namespace // 命名空间
   * @param tableName Single table name // 单个表名
   * @throws ParameterException if one of the argument values is wrong // 如果参数值错误则抛出参数异常
   */
  private void validateImportTarget(String controlFilePath, String namespace, String tableName) { // 验证导入目标的私有方法
    // Throw an error if there was no clear imports target specified // 如果没有明确指定导入目标则抛出错误
    if (StringUtils.isBlank(controlFilePath) // 如果控制文件路径为空
        && (StringUtils.isBlank(namespace) || StringUtils.isBlank(tableName))) { // 并且命名空间或表名也为空
      throw new ParameterException( // 抛出参数异常
          spec.commandLine(), // 使用命令规范创建异常
          DataLoaderError.IMPORT_TARGET_MISSING.buildMessage()); // 构建导入目标缺失的错误消息
    }

    // Make sure the control file exists when a path is provided // 当提供路径时确保控制文件存在
    if (!StringUtils.isBlank(controlFilePath)) { // 如果控制文件路径不为空
      Path path = Paths.get(controlFilePath); // 将路径字符串转换为Path对象
      if (!Files.exists(path)) { // 如果文件不存在
        throw new ParameterException( // 抛出参数异常
            spec.commandLine(), // 使用命令规范创建异常
            DataLoaderError.MISSING_IMPORT_FILE.buildMessage( // 构建导入文件缺失的错误消息
                controlFilePath, FILE_OPTION_NAME_LONG_FORMAT)); // 传入文件路径和选项名称
      }
    }
  }

  /**
   * Validate log directory path // 验证日志目录路径
   *
   * @param logDirectory log directory path // 日志目录路径
   * @throws ParameterException if the path is invalid // 如果路径无效则抛出参数异常
   */
  private void validateLogDirectory(String logDirectory) throws ParameterException { // 验证日志目录的私有方法
    Path logDirectoryPath; // 声明日志目录路径变量
    if (!StringUtils.isBlank(logDirectory)) { // 如果用户提供了日志目录路径
      // User-provided log directory via CLI argument // 用户通过CLI参数提供的日志目录
      logDirectoryPath = Paths.get(logDirectory); // 将路径字符串转换为Path对象

      if (Files.exists(logDirectoryPath)) { // 如果目录已存在
        // Check if the provided directory is writable // 检查提供的目录是否可写
        if (!Files.isWritable(logDirectoryPath)) { // 如果目录不可写
          throw new ParameterException( // 抛出参数异常
              spec.commandLine(), // 使用命令规范创建异常
              DataLoaderError.LOG_DIRECTORY_CREATION_FAILED.buildMessage( // 构建日志目录创建失败的消息
                  logDirectoryPath.toAbsolutePath())); // 传入目录的绝对路径
        }
      } else { // 如果目录不存在
        // Create the log directory if it doesn't exist // 如果目录不存在则创建
        try { // 尝试创建目录
          Files.createDirectories(logDirectoryPath); // 创建目录（包括所有不存在的父目录）
        } catch (IOException e) { // 捕获IO异常
          throw new ParameterException( // 抛出参数异常
              spec.commandLine(), // 使用命令规范创建异常
              DataLoaderError.LOG_DIRECTORY_CREATION_FAILED.buildMessage( // 构建日志目录创建失败的消息
                  logDirectoryPath.toAbsolutePath())); // 传入目录的绝对路径
        }
      }
      return; // 验证通过，直接返回
    }

    // Use the current working directory as the log directory // 使用当前工作目录作为日志目录
    logDirectoryPath = Paths.get(System.getProperty("user.dir")); // 获取系统当前工作目录

    // Check if the current working directory is writable // 检查当前工作目录是否可写
    if (!Files.isWritable(logDirectoryPath)) { // 如果目录不可写
      throw new ParameterException( // 抛出参数异常
          spec.commandLine(), // 使用命令规范创建异常
          DataLoaderError.LOG_DIRECTORY_WRITE_ACCESS_DENIED.buildMessage( // 构建日志目录写入权限被拒绝的消息
              logDirectoryPath.toAbsolutePath())); // 传入目录的绝对路径
    }
  }

  /**
   * Validate transaction mode configuration by attempting to start and abort a transaction // 通过尝试启动和中止事务来验证事务模式配置
   *
   * @param transactionFactory transaction factory to test // 要测试的事务工厂
   * @throws ParameterException if transaction mode is incompatible with the configured transaction // 如果事务模式与配置的事务管理器不兼容则抛出参数异常
   *     manager
   */
  void validateTransactionMode(TransactionFactory transactionFactory) { // 验证事务模式的包私有方法
    // Only validate when in TRANSACTION mode // 仅在事务模式下进行验证
    if (scalarDbMode != ScalarDbMode.TRANSACTION) { // 如果不是事务模式
      return; // 直接返回，无需验证
    }

    DistributedTransaction transaction = null; // 初始化事务对象为null
    try { // 尝试执行验证逻辑
      // Try to start a read only transaction to verify the transaction manager is properly // 尝试启动只读事务以验证事务管理器已正确配置
      // configured
      transaction = transactionFactory.getTransactionManager().startReadOnly(); // 启动一个只读事务
    } catch (UnsupportedOperationException e) { // 捕获不支持的操作异常
      // Transaction mode is not supported by the configured transaction manager // 事务模式不被配置的事务管理器支持
      throw new ParameterException( // 抛出参数异常
          spec.commandLine(), // 使用命令规范创建异常
          DataLoaderError.INVALID_TRANSACTION_MODE.buildMessage(e.getMessage()), // 构建无效事务模式的错误消息
          e); // 传入原始异常
    } catch (Exception e) { // 捕获其他异常
      // Other exceptions - configuration or runtime error // 其他异常 - 配置或运行时错误
      throw new ParameterException( // 抛出参数异常
          spec.commandLine(), // 使用命令规范创建异常
          DataLoaderError.TRANSACTION_MODE_VALIDATION_FAILED.buildMessage(e.getMessage()), // 构建事务模式验证失败的错误消息
          e); // 传入原始异常
    } finally { // 确保资源清理
      // Ensure transaction is aborted // 确保事务被中止
      if (transaction != null) { // 如果事务对象不为null
        try { // 尝试中止事务
          transaction.abort(); // 调用中止方法
        } catch (Exception ignored) { // 捕获清理过程中的异常
          // Ignore errors during cleanup // 忽略清理过程中的错误
        }
      }
    }
  }

  /**
   * Generate control file from a valid control file path // 从有效的控制文件路径生成控制文件对象
   *
   * @param controlFilePath control directory path // 控制文件路径
   * @return {@code Optional<ControlFile>} generated control file object // 返回生成的控制文件对象的Optional包装
   * @throws ParameterException if the path is invalid // 如果路径无效则抛出参数异常
   */
  private Optional<ControlFile> parseControlFileFromPath(String controlFilePath) { // 解析控制文件的私有方法
    if (StringUtils.isBlank(controlFilePath)) { // 如果控制文件路径为空
      return Optional.empty(); // 返回空的Optional
    }
    try { // 尝试解析控制文件
      ObjectMapper objectMapper = new ObjectMapper(); // 创建Jackson对象映射器
      ControlFile controlFile = // 解析JSON文件为控制文件对象
          objectMapper.readValue(new File(controlFilePath), ControlFile.class); // 读取文件并反序列化为ControlFile类
      return Optional.of(controlFile); // 返回包含控制文件的Optional
    } catch (IOException e) { // 捕获IO异常
      throw new ParameterException( // 抛出参数异常
          spec.commandLine(), // 使用命令规范创建异常
          DataLoaderError.INVALID_CONTROL_FILE.buildMessage(controlFilePath)); // 构建无效控制文件的错误消息
    }
  }

  /**
   * Validates that deprecated and new options are not both specified. // 验证已弃用的选项和新选项没有同时被指定
   *
   * @throws ParameterException if both old and new options are specified // 如果同时指定了旧选项和新选项则抛出参数异常
   */
  private void validateDeprecatedOptions() { // 验证已弃用选项的私有方法
    validateDeprecatedOptionPair( // 验证线程选项配对
        spec.commandLine(), // 命令行对象
        DEPRECATED_THREADS_OPTION, // 已弃用的线程选项
        MAX_THREADS_OPTION, // 新的最大线程选项
        MAX_THREADS_OPTION_SHORT); // 最大线程选项的短格式
    validateDeprecatedOptionPair( // 验证日志成功记录选项配对
        spec.commandLine(), // 命令行对象
        DEPRECATED_LOG_SUCCESS_RECORDS_OPTION, // 已弃用的日志成功记录选项
        ENABLE_LOG_SUCCESS_RECORDS_OPTION, // 新的启用日志成功记录选项
        ENABLE_LOG_SUCCESS_RECORDS_OPTION_SHORT); // 启用日志成功记录选项的短格式
  }

  /**
   * Generate import options object from provided cli parameter data // 从提供的CLI参数数据生成导入选项对象
   *
   * @param controlFile control file // 控制文件对象
   * @return ImportOptions generated import options object // 返回生成的导入选项对象
   */
  private ImportOptions createImportOptions(ControlFile controlFile) { // 创建导入选项的私有方法
    ImportOptions.ImportOptionsBuilder builder = // 创建导入选项构建器
        ImportOptions.builder() // 使用构建器模式
            .fileFormat(sourceFileFormat) // 设置源文件格式
            .requireAllColumns(requireAllColumns) // 设置是否要求所有列
            .prettyPrint(prettyPrint) // 设置是否美化输出
            .controlFile(controlFile) // 设置控制文件
            .controlFileValidationLevel(controlFileValidation) // 设置控制文件验证级别
            .logRawRecord(logRawRecord) // 设置是否记录原始记录
            .logSuccessRecords(enableLogSuccessRecords) // 设置是否记录成功记录
            .ignoreNullValues(ignoreNullValues) // 设置是否忽略空值
            .namespace(namespace) // 设置命名空间
            .dataChunkSize(dataChunkSize) // 设置数据块大小
            .transactionBatchSize(transactionSize) // 设置事务批处理大小
            .maxThreads(maxThreads) // 设置最大线程数
            .dataChunkQueueSize(dataChunkQueueSize) // 设置数据块队列大小
            .tableName(tableName); // 设置表名

    // Import mode // 导入模式配置
    if (importMode != null) { // 如果指定了导入模式
      builder.importMode(importMode); // 设置导入模式
    }
    if (!splitLogMode) { // 如果不是分割日志模式
      builder.logMode(LogMode.SINGLE_FILE); // 设置为单文件日志模式
    }

    // CSV options // CSV特定选项配置
    if (sourceFileFormat.equals(FileFormat.CSV)) { // 如果源文件格式是CSV
      builder.delimiter(delimiter); // 设置分隔符
      if (!StringUtils.isBlank(customHeaderRow)) { // 如果提供了自定义表头行
        builder.customHeaderRow(customHeaderRow); // 设置自定义表头行
      }
    }
    return builder.build(); // 构建并返回导入选项对象
  }
}