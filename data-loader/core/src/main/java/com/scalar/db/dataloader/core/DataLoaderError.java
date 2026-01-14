package com.scalar.db.dataloader.core; // 数据加载器核心包，包含数据加载相关的核心类和错误定义

import com.scalar.db.common.error.Category; // 导入错误分类枚举，用于区分用户错误和内部错误
import com.scalar.db.common.error.ScalarDbError; // 导入ScalarDB错误接口，定义了错误处理的标准契约

public enum DataLoaderError implements ScalarDbError { // 数据加载器错误枚举类，实现了ScalarDB错误接口，定义了数据加载过程中所有可能的错误类型

  //
  // Errors for the user error category
  //
  INVALID_DATA_CHUNK_QUEUE_SIZE( // 用户错误：数据块队列大小无效
      Category.USER_ERROR, "0000", "Data chunk queue size must be greater than 0", "", ""), // 错误分类为用户错误，错误码0000，错误消息提示队列大小必须大于0
  DIRECTORY_WRITE_ACCESS_NOT_ALLOWED( // 用户错误：目录写入权限不允许
      Category.USER_ERROR, // 错误分类为用户错误
      "0001", // 错误码0001
      "The directory '%s' does not have write permissions. Please ensure that the current user has write access to the directory", // 错误消息提示目录没有写入权限
      "", // 错误原因为空
      ""), // 错误解决方案为空
  DIRECTORY_CREATE_FAILED( // 用户错误：目录创建失败
      Category.USER_ERROR, // 错误分类为用户错误
      "0002", // 错误码0002
      "Failed to create the directory '%s'. Please check if you have sufficient permissions and if there are any file system restrictions. Details: %s", // 错误消息提示目录创建失败，建议检查权限和文件系统限制
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_DIRECTORY_NOT_ALLOWED( // 用户错误：不允许缺少目录
      Category.USER_ERROR, "0003", "Directory path cannot be null or empty", "", ""), // 错误消息提示目录路径不能为空
  MISSING_FILE_EXTENSION( // 用户错误：缺少文件扩展名
      Category.USER_ERROR, // 错误分类为用户错误
      "0004", // 错误码0004
      "No file extension was found in the provided file name %s", // 错误消息提示在提供的文件名中未找到文件扩展名
      "", // 错误原因为空
      ""), // 错误解决方案为空
  INVALID_FILE_EXTENSION( // 用户错误：无效的文件扩展名
      Category.USER_ERROR, // 错误分类为用户错误
      "0005", // 错误码0005
      "Invalid file extension: %s. Allowed extensions are: %s", // 错误消息提示文件扩展名无效，并列出允许的扩展名
      "", // 错误原因为空
      ""), // 错误解决方案为空
  INVALID_COLUMN_NON_EXISTENT( // 用户错误：无效的列不存在
      Category.USER_ERROR, // 错误分类为用户错误
      "0006", // 错误码0006
      "Invalid key: Column %s does not exist in the table %s in namespace %s", // 错误消息提示指定的列在表和命名空间中不存在
      "", // 错误原因为空
      ""), // 错误解决方案为空
  INVALID_BASE64_ENCODING_FOR_COLUMN_VALUE( // 用户错误：列值的Base64编码无效
      Category.USER_ERROR, // 错误分类为用户错误
      "0007", // 错误码0007
      "Invalid base64 encoding for blob value '%s' for column %s in table %s in namespace %s", // 错误消息提示blob值的Base64编码无效
      "", // 错误原因为空
      ""), // 错误解决方案为空
  INVALID_NUMBER_FORMAT_FOR_COLUMN_VALUE( // 用户错误：列值的数字格式无效
      Category.USER_ERROR, // 错误分类为用户错误
      "0008", // 错误码0008
      "Invalid number '%s' specified for column %s in table %s in namespace %s", // 错误消息提示为列指定的数字格式无效
      "", // 错误原因为空
      ""), // 错误解决方案为空
  ERROR_METHOD_NULL_ARGUMENT( // 用户错误：方法参数为空错误
      Category.USER_ERROR, "0009", "Method null argument not allowed", "", ""), // 错误消息提示不允许方法参数为空
  CLUSTERING_KEY_NOT_FOUND( // 用户错误：未找到聚类键
      Category.USER_ERROR, "0010", "The provided clustering key %s was not found", "", ""), // 错误消息提示提供的聚类键未找到
  INVALID_PROJECTION(Category.USER_ERROR, "0011", "The column '%s' was not found", "", ""), // 用户错误：无效的投影，提示列未找到
  INCOMPLETE_PARTITION_KEY( // 用户错误：分区键不完整
      Category.USER_ERROR, // 错误分类为用户错误
      "0012", // 错误码0012
      "The provided partition key is incomplete. Required key: %s", // 错误消息提示提供的分区键不完整，并显示必需的键
      "", // 错误原因为空
      ""), // 错误解决方案为空
  CLUSTERING_KEY_ORDER_MISMATCH( // 用户错误：聚类键顺序不匹配
      Category.USER_ERROR, // 错误分类为用户错误
      "0013", // 错误码0013
      "The provided clustering-key order does not match the table schema. Required order: %s", // 错误消息提示聚类键顺序与表架构不匹配
      "", // 错误原因为空
      ""), // 错误解决方案为空
  PARTITION_KEY_ORDER_MISMATCH( // 用户错误：分区键顺序不匹配
      Category.USER_ERROR, // 错误分类为用户错误
      "0014", // 错误码0014
      "The provided partition-key order does not match the table schema. Required order: %s", // 错误消息提示分区键顺序与表架构不匹配
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_NAMESPACE_OR_TABLE( // 用户错误：缺少命名空间或表
      Category.USER_ERROR, "0015", "Missing namespace or table: %s, %s", "", ""), // 错误消息提示缺少命名空间或表
  TABLE_METADATA_RETRIEVAL_FAILED( // 用户错误：表元数据检索失败
      Category.USER_ERROR, "0016", "Failed to retrieve table metadata. Details: %s", "", ""), // 错误消息提示表元数据检索失败
  DUPLICATE_DATA_MAPPINGS( // 用户错误：重复的数据映射
      Category.USER_ERROR, // 错误分类为用户错误
      "0017", // 错误码0017
      "Duplicate data mappings found for table '%s' in the control file", // 错误消息提示在控制文件中发现重复的数据映射
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_COLUMN_MAPPING( // 用户错误：缺少列映射
      Category.USER_ERROR, // 错误分类为用户错误
      "0018", // 错误码0018
      "No mapping found for column '%s' in table '%s' in the control file. Control file validation set at 'FULL'. All columns need to be mapped", // 错误消息提示控制文件中缺少列映射，控制文件验证设置为FULL，所有列都需要映射
      "", // 错误原因为空
      ""), // 错误解决方案为空
  CONTROL_FILE_MISSING_DATA_MAPPINGS( // 用户错误：控制文件缺少数据映射
      Category.USER_ERROR, "0019", "The control file is missing data mappings", "", ""), // 错误消息提示控制文件缺少数据映射
  TARGET_COLUMN_NOT_FOUND( // 用户错误：未找到目标列
      Category.USER_ERROR, // 错误分类为用户错误
      "0020", // 错误码0020
      "The target column '%s' for source field '%s' could not be found in table '%s'", // 错误消息提示在表中未找到源字段对应的目标列
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_PARTITION_KEY( // 用户错误：缺少分区键
      Category.USER_ERROR, // 错误分类为用户错误
      "0021", // 错误码0021
      "The required partition key '%s' is missing in the control file mapping for table '%s'", // 错误消息提示控制文件映射中缺少必需的分区键
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_CLUSTERING_KEY( // 用户错误：缺少聚类键
      Category.USER_ERROR, // 错误分类为用户错误
      "0022", // 错误码0022
      "The required clustering key '%s' is missing in the control file mapping for table '%s'", // 错误消息提示控制文件映射中缺少必需的聚类键
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MULTIPLE_MAPPINGS_FOR_COLUMN_FOUND( // 用户错误：发现列的多个映射
      Category.USER_ERROR, // 错误分类为用户错误
      "0023", // 错误码0023
      "Duplicated data mappings found for column '%s' in table '%s'", // 错误消息提示在表中发现列的重复数据映射
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_CLUSTERING_KEY_COLUMN( // 用户错误：缺少聚类键列
      Category.USER_ERROR, // 错误分类为用户错误
      "0024", // 错误码0024
      "Missing required field or column mapping for clustering key %s", // 错误消息提示缺少聚类键的必需字段或列映射
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_PARTITION_KEY_COLUMN( // 用户错误：缺少分区键列
      Category.USER_ERROR, // 错误分类为用户错误
      "0025", // 错误码0025
      "Missing required field or column mapping for partition key %s", // 错误消息提示缺少分区键的必需字段或列映射
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_COLUMN(Category.USER_ERROR, "0026", "Missing field or column mapping for %s", "", ""), // 用户错误：缺少列，提示缺少字段或列映射
  VALUE_TO_STRING_CONVERSION_FAILED( // 用户错误：值到字符串转换失败
      Category.USER_ERROR, // 错误分类为用户错误
      "0027", // 错误码0027
      "Something went wrong while converting the ScalarDB values to strings. The table metadata and Value datatype probably do not match. Details: %s", // 错误消息提示ScalarDB值转换为字符串时出现问题，表元数据和值数据类型可能不匹配
      "", // 错误原因为空
      ""), // 错误解决方案为空
  FILE_FORMAT_NOT_SUPPORTED( // 用户错误：不支持的文件格式
      Category.USER_ERROR, "0028", "The provided file format is not supported : %s", "", ""), // 错误消息提示提供的文件格式不支持
  COULD_NOT_FIND_PARTITION_KEY( // 用户错误：无法找到分区键
      Category.USER_ERROR, "0029", "Could not find the partition key", "", ""), // 错误消息提示无法找到分区键
  UPSERT_INSERT_MISSING_COLUMNS( // 用户错误：UPSERT转换为INSERT时缺少列
      Category.USER_ERROR, // 错误分类为用户错误
      "0030", // 错误码0030
      "The source record needs to contain all fields if the UPSERT turns into an INSERT", // 错误消息提示如果UPSERT转换为INSERT，源记录需要包含所有字段
      "", // 错误原因为空
      ""), // 错误解决方案为空
  DATA_ALREADY_EXISTS(Category.USER_ERROR, "0031", "Record already exists", "", ""), // 用户错误：数据已存在
  DATA_NOT_FOUND(Category.USER_ERROR, "0032", "Record was not found", "", ""), // 用户错误：数据未找到
  COULD_NOT_FIND_CLUSTERING_KEY( // 用户错误：无法找到聚类键
      Category.USER_ERROR, "0033", "Could not find the clustering key", "", ""), // 错误消息提示无法找到聚类键
  TABLE_METADATA_MISSING(Category.USER_ERROR, "0034", "No table metadata found", "", ""), // 用户错误：缺少表元数据
  MISSING_SOURCE_FIELD( // 用户错误：缺少源字段
      Category.USER_ERROR, // 错误分类为用户错误
      "0035", // 错误码0035
      "The data映射源字段 '%s' for table '%s' is missing in the JSON data record", // 错误消息提示JSON数据记录中缺少表的数据映射源字段
      "", // 错误原因为空
      ""), // 错误解决方案为空
  CSV_DATA_MISMATCH( // 用户错误：CSV数据不匹配
      Category.USER_ERROR, "0036", "The CSV row: %s does not match header: %s", "", ""), // 错误消息提示CSV行与表头不匹配
  JSON_CONTENT_START_ERROR( // 用户错误：JSON内容起始错误
      Category.USER_ERROR, "0037", "Expected JSON file content to be an array", "", ""), // 错误消息提示期望JSON文件内容为数组
  IMPORT_TARGET_MISSING( // 用户错误：缺少导入目标
      Category.USER_ERROR, // 错误分类为用户错误
      "0038", // 错误码0038
      "Missing option: either the '--namespace' and '--table' options or the '--control-file' option must be specified", // 错误消息提示缺少选项，必须指定命名空间和表选项或控制文件选项
      "", // 错误原因为空
      ""), // 错误解决方案为空
  MISSING_IMPORT_FILE( // 用户错误：缺少导入文件
      Category.USER_ERROR, // 错误分类为用户错误
      "0039", // 错误码0039
      "The file '%s' specified by the argument '%s' does not exist", // 错误消息提示参数指定的文件不存在
      "", // 错误原因为空
      ""), // 错误解决方案为空
  LOG_DIRECTORY_WRITE_ACCESS_DENIED( // 用户错误：日志目录写入访问被拒绝
      Category.USER_ERROR, "0040", "Cannot write to the log directory: %s", "", ""), // 错误消息提示无法写入日志目录
  LOG_DIRECTORY_CREATION_FAILED( // 用户错误：日志目录创建失败
      Category.USER_ERROR, "0041", "Failed to create the log directory: %s", "", ""), // 错误消息提示日志目录创建失败
  INVALID_CONTROL_FILE( // 用户错误：无效的控制文件
      Category.USER_ERROR, "0042", "Failed to parse the control file: %s", "", ""), // 错误消息提示控制文件解析失败
  DIRECTORY_WRITE_ACCESS( // 用户错误：目录写入访问
      Category.USER_ERROR, // 错误分类为用户错误
      "0043", // 错误码0043
      "No permission to create or write files in the directory: %s", // 错误消息提示没有权限在目录中创建或写入文件
      "", // 错误原因为空
      ""), // 错误解决方案为空
  DIRECTORY_CREATION_FAILED( // 用户错误：目录创建失败
      Category.USER_ERROR, "0044", "Failed to create the directory: %s", "", ""), // 错误消息提示目录创建失败
  PATH_IS_NOT_A_DIRECTORY( // 用户错误：路径不是目录
      Category.USER_ERROR, "0045", "Path exists but is not a directory: %s", "", ""), // 错误消息提示路径存在但不是目录
  FILE_PATH_IS_BLANK(Category.USER_ERROR, "0046", "File path must not be blank", "", ""), // 用户错误：文件路径为空
  FILE_NOT_FOUND(Category.USER_ERROR, "0047", "File not found: %s", "", ""), // 用户错误：文件未找到
  INVALID_DATE_TIME_FOR_COLUMN_VALUE( // 用户错误：列值的日期时间无效
      Category.USER_ERROR, // 错误分类为用户错误
      "0048", // 错误码0048
      "Invalid date time value '%s' specified for column %s in table %s in namespace %s", // 错误消息提示为列指定的日期时间值无效
      "", // 错误原因为空
      ""), // 错误解决方案为空
  NULL_OR_EMPTY_KEY_VALUE_INPUT( // 用户错误：键值输入为空或空字符串
      Category.USER_ERROR, "0049", "Key value cannot be null or empty", "", ""), // 错误消息提示键值不能为空或空字符串
  INVALID_KEY_VALUE_INPUT( // 用户错误：无效的键值输入
      Category.USER_ERROR, "0050", "Invalid key-value format: %s", "", ""), // 错误消息提示键值格式无效
  SPLIT_INPUT_VALUE_NULL( // 用户错误：分割输入值为空
      Category.USER_ERROR, "0051", "Value must not be null", "", ""), // 错误消息提示值不能为空
  SPLIT_INPUT_DELIMITER_NULL( // 用户错误：分割输入分隔符为空
      Category.USER_ERROR, "0052", "Delimiter must not be null", "", ""), // 错误消息提示分隔符不能为空
  CONFIG_FILE_PATH_BLANK( // 用户错误：配置文件路径为空
      Category.USER_ERROR, "0053", "Config file path must not be blank", "", ""), // 错误消息提示配置文件路径不能为空
  INVALID_DATA_CHUNK_SIZE( // 用户错误：无效的数据块大小
      Category.USER_ERROR, "0054", "Data chunk size must be greater than 0", "", ""), // 错误消息提示数据块大小必须大于0
  INVALID_TRANSACTION_SIZE( // 用户错误：无效的事务大小
      Category.USER_ERROR, "0055", "Transaction size must be greater than 0", "", ""), // 错误消息提示事务大小必须大于0
  INVALID_MAX_THREADS( // 用户错误：无效的最大线程数
      Category.USER_ERROR, "0056", "Number of max threads must be greater than 0", "", ""), // 错误消息提示最大线程数必须大于0
  DEPRECATED_AND_NEW_OPTION_BOTH_SPECIFIED( // 用户错误：同时指定了已弃用和新选项
      Category.USER_ERROR, // 错误分类为用户错误
      "0057", // 错误码0057
      "Cannot specify both deprecated option '%s' and new option '%s'. Please use only '%s'", // 错误消息提示不能同时指定已弃用选项和新选项，建议只使用新选项
      "", // 错误原因为空
      ""), // 错误解决方案为空
  INVALID_TRANSACTION_MODE( // 用户错误：无效的事务模式
      Category.USER_ERROR, // 错误分类为用户错误
      "0058", // 错误码0058
      "TRANSACTION mode is not compatible with the current configuration. Please try with STORAGE mode or check your ScalarDB configuration. Details: %s", // 错误消息提示事务模式与当前配置不兼容，建议使用STORAGE模式或检查ScalarDB配置
      "", // 错误原因为空
      ""), // 错误解决方案为空
  TRANSACTION_MODE_VALIDATION_FAILED( // 用户错误：事务模式验证失败
      Category.USER_ERROR, "0059", "Failed to validate TRANSACTION mode. Details: %s", "", ""), // 错误消息提示事务模式验证失败

  //
  // Errors for the internal error category
  //
  ERROR_CRUD_EXCEPTION( // 内部错误：CRUD异常错误
      Category.INTERNAL_ERROR, // 错误分类为内部错误
      "0000", // 错误码0000
      "A problem occurred while trying to save the data. Details: %s", // 错误消息提示尝试保存数据时出现问题
      "", // 错误原因为空
      ""), // 错误解决方案为空
  ERROR_SCAN( // 内部错误：扫描错误
      Category.INTERNAL_ERROR, // 错误分类为内部错误
      "0001", // 错误码0001
      "A problem occurred while scanning. Are you sure you are running in the correct transaction mode? Details: %s", // 错误消息提示扫描时出现问题，询问是否在正确的事务模式下运行
      "", // 错误原因为空
      ""), // 错误解决方案为空
  CSV_FILE_READ_FAILED( // 内部错误：CSV文件读取失败
      Category.INTERNAL_ERROR, "0002", "Failed to read CSV file. Details: %s", "", ""), // 错误消息提示CSV文件读取失败
  CSV_FILE_HEADER_READ_FAILED( // 内部错误：CSV文件表头读取失败
      Category.INTERNAL_ERROR, "0003", "Failed to CSV read header line. Details: %s", "", ""), // 错误消息提示CSV表头行读取失败
  DATA_CHUNK_PROCESS_FAILED( // 内部错误：数据块处理失败
      Category.INTERNAL_ERROR, // 错误分类为内部错误
      "0004", // 错误码0004
      "Data chunk processing was interrupted. Details: %s", // 错误消息提示数据块处理被中断
      "", // 错误原因为空
      ""), // 错误解决方案为空
  JSON_FILE_READ_FAILED( // 内部错误：JSON文件读取失败
      Category.INTERNAL_ERROR, "0005", "Failed to read JSON file. Details: %s", "", ""), // 错误消息提示JSON文件读取失败
  JSONLINES_FILE_READ_FAILED( // 内部错误：JSON Lines文件读取失败
      Category.INTERNAL_ERROR, "0006", "Failed to read JSON Lines file. Details: %s", "", ""), // 错误消息提示JSON Lines文件读取失败
  ;

  private static final String COMPONENT_NAME = "DB-DATA-LOADER"; // 静态常量，定义组件名称为DB-DATA-LOADER，用于标识数据加载器组件

  private final Category category; // 私有最终成员变量，存储错误分类，区分用户错误和内部错误
  private final String id; // 私有最终成员变量，存储错误ID，用于唯一标识每个错误类型
  private final String message; // 私有最终成员变量，存储错误消息，描述错误的详细信息
  private final String cause; // 私有最终成员变量，存储错误原因，解释错误发生的原因
  private final String solution; // 私有最终成员变量，存储错误解决方案，提供解决错误的建议

  DataLoaderError(Category category, String id, String message, String cause, String solution) { // 构造函数，初始化错误枚举实例，接收错误分类、ID、消息、原因和解决方案参数
    validate(COMPONENT_NAME, category, id, message, cause, solution); // 调用验证方法，验证错误参数的有效性

    this.category = category; // 将参数赋值给成员变量category
    this.id = id; // 将参数赋值给成员变量id
    this.message = message; // 将参数赋值给成员变量message
    this.cause = cause; // 将参数赋值给成员变量cause
    this.solution = solution; // 将参数赋值给成员变量solution
  }

  @Override // 重写注解，表示该方法实现了接口中的方法
  public String getComponentName() { // 获取组件名称的方法，返回数据加载器的组件名称
    return COMPONENT_NAME; // 返回静态常量组件名称DB-DATA-LOADER
  }

  @Override // 重写注解，表示该方法实现了接口中的方法
  public Category getCategory() { // 获取错误分类的方法，返回错误的分类类型
    return category; // 返回成员变量category，表示该错误的分类
  }

  @Override // 重写注解，表示该方法实现了接口中的方法
  public String getId() { // 获取错误ID的方法，返回错误的唯一标识符
    return id; // 返回成员变量id，表示该错误的ID
  }

  @Override // 重写注解，表示该方法实现了接口中的方法
  public String getMessage() { // 获取错误消息的方法，返回错误的详细描述信息
    return message; // 返回成员变量message，表示该错误的描述信息
  }

  @Override // 重写注解，表示该方法实现了接口中的方法
  public String getCause() { // 获取错误原因的方法，返回错误发生的原因
    return cause; // 返回成员变量cause，表示该错误的原因
  }

  @Override // 重写注解，表示该方法实现了接口中的方法
  public String getSolution() { // 获取错误解决方案的方法，返回解决错误的建议
    return solution; // 返回成员变量solution，表示该错误的解决方案
  }
} // 类结束大括号