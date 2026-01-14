package com.scalar.db.schemaloader;

import com.scalar.db.common.error.Category;
import com.scalar.db.common.error.ScalarDbError;

public enum SchemaLoaderError implements ScalarDbError { // Schema加载器错误枚举类,实现了ScalarDbError接口,定义了Schema加载过程中可能出现的所有错误类型,属于scalardb框架的schema-loader模块,负责管理Schema加载、验证和导入过程中的错误信息

  //
  // Errors for the user error category
  //
  TABLE_NOT_FOUND(Category.USER_ERROR, "0000", "The table does not exist. Table: %s", "", ""), // 表不存在错误,当查询或操作不存在的表时抛出,属于用户错误类别
  ALTERING_PARTITION_KEYS_NOT_SUPPORTED( // 不支持修改分区键错误,当尝试修改表的分区键时抛出,分区键一旦创建不可修改
      Category.USER_ERROR, // 错误类别为用户错误
      "0001", // 错误编号0001
      "The partition keys for the table %s.%s were modified, but altering partition keys is not supported", // 错误消息模板,包含表名和命名空间
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  ALTERING_CLUSTERING_KEYS_NOT_SUPPORTED( // 不支持修改聚集键错误,当尝试修改表的聚集键时抛出,聚集键一旦创建不可修改
      Category.USER_ERROR, // 错误类别为用户错误
      "0002", // 错误编号0002
      "The clustering keys for the table %s.%s were modified, but altering clustering keys is not supported", // 错误消息模板
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  ALTERING_CLUSTERING_ORDER_NOT_SUPPORTED( // 不支持修改聚集键排序错误,当尝试修改聚集键的排序方式(ASC/DESC)时抛出
      Category.USER_ERROR, // 错误类别为用户错误
      "0003", // 错误编号0003
      "The clustering order of the table %s.%s were modified, but altering the clustering order is not supported", // 错误消息模板
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  DELETING_COLUMN_NOT_SUPPORTED( // 不支持删除列错误,当尝试在ALTER TABLE操作中删除列时抛出,scalardb不支持列删除操作
      Category.USER_ERROR, // 错误类别为用户错误
      "0004", // 错误编号0004
      "The column %s in the table %s.%s has been deleted. Column deletion is not supported when altering a table", // 错误消息模板,包含列名、表名和命名空间
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  ALTERING_COLUMN_DATA_TYPE_NOT_SUPPORTED( // 不支持修改列数据类型错误,当尝试修改列的数据类型时抛出,列数据类型一旦创建不可修改
      Category.USER_ERROR, // 错误类别为用户错误
      "0005", // 错误编号0005
      "The data type for the column %s in the table %s.%s was modified, but altering data types is not supported", // 错误消息模板,包含列名、表名和命名空间
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  SPECIFYING_SCHEMA_FILE_REQUIRED_WHEN_USING_REPAIR_ALL( // 使用--repair-all选项时必须指定--schema-file错误,当使用repair-all功能但未提供schema文件时抛出
      Category.USER_ERROR, // 错误类别为用户错误
      "0006", // 错误编号0006
      "Specifying the '--schema-file' option is required when using the '--repair-all' option", // 错误消息模板
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  SPECIFYING_SCHEMA_FILE_REQUIRED_WHEN_USING_ALTER( // 使用--alter选项时必须指定--schema-file错误,当使用alter功能但未提供schema文件时抛出
      Category.USER_ERROR, // 错误类别为用户错误
      "0007", // 错误编号0007
      "Specifying the '--schema-file' option is required when using the '--alter' option", // 错误消息模板
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  SPECIFYING_SCHEMA_FILE_REQUIRED_WHEN_USING_IMPORT( // 使用--import选项时必须指定--schema-file错误,当使用import功能但未提供schema文件时抛出
      Category.USER_ERROR, // 错误类别为用户错误
      "0008", // 错误编号0008
      "Specifying the '--schema-file' option is required when using the '--import' option", // 错误消息模板
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  SPECIFYING_COORDINATOR_WITH_IMPORT_NOT_ALLOWED( // 不允许在--import选项中使用--coordinator错误,当尝试同时使用import和coordinator选项时抛出,需要单独创建coordinator表
      Category.USER_ERROR, // 错误类别为用户错误
      "0009", // 错误编号0009
      "Specifying the '--coordinator' option with the '--import' option is not allowed." // 错误消息模板
          + " Create Coordinator tables separately", // 错误消息续,提示需要单独创建coordinator表
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  READING_CONFIG_FILE_FAILED( // 读取配置文件失败错误,当无法读取数据库配置文件时抛出,通常由于文件不存在或权限问题
      Category.USER_ERROR, // 错误类别为用户错误
      "0010", // 错误编号0010
      "Reading the configuration file failed. File: %s", // 错误消息模板,包含配置文件路径
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  READING_SCHEMA_FILE_FAILED( // 读取schema文件失败错误,当无法读取schema定义文件时抛出,通常由于文件不存在或权限问题
      Category.USER_ERROR, // 错误类别为用户错误
      "0011", // 错误编号0011
      "Reading the schema file failed. File: %s", // 错误消息模板,包含schema文件路径
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  PARSING_SCHEMA_JSON_FAILED( // 解析schema JSON失败错误,当schema文件的JSON格式不正确或包含非法内容时抛出
      Category.USER_ERROR, // 错误类别为用户错误
      "0012", // 错误编号0012
      "Parsing the schema JSON failed. Details: %s", // 错误消息模板,包含解析失败的详细信息
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  PARSE_ERROR_TABLE_NAME_MUST_CONTAIN_NAMESPACE_AND_TABLE( // 表名解析错误,表名必须包含命名空间和表名两部分,格式应为namespace.table
      Category.USER_ERROR, // 错误类别为用户错误
      "0013", // 错误编号0013
      "The table name must contain the namespace and the table. Table: %s", // 错误消息模板,包含错误的表名
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  PARSE_ERROR_PARTITION_KEY_MUST_BE_SPECIFIED( // 分区键未指定解析错误,表定义中必须指定至少一个分区键,分区键用于数据分片
      Category.USER_ERROR, // 错误类别为用户错误
      "0014", // 错误编号0014
      "The partition key must be specified. Table: %s", // 错误消息模板,包含表名
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  PARSE_ERROR_INVALID_CLUSTERING_KEY_FORMAT( // 聚集键格式无效解析错误,聚集键格式必须为column_name或column_name ASC/DESC,用于定义数据排序
      Category.USER_ERROR, // 错误类别为用户错误
      "0015", // 错误编号0015
      "Invalid clustering-key format. The clustering key must be in the format of 'column_name' or 'column_name ASC/DESC'." // 错误消息模板
          + " Table: %s; Clustering key: %s", // 错误消息续,包含表名和错误的聚集键
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  PARSE_ERROR_COLUMNS_NOT_SPECIFIED( // 列未指定解析错误,表定义中必须指定至少一个列,列定义包含列名和数据类型
      Category.USER_ERROR, // 错误类别为用户错误
      "0016", // 错误编号0016
      "Columns must be specified. Table: %s", // 错误消息模板,包含表名
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  PARSE_ERROR_INVALID_COLUMN_TYPE( // 列类型无效解析错误,当指定的列数据类型不被scalardb支持时抛出,scalardb支持INT、BIGINT、FLOAT、DOUBLE、TEXT、BLOB、BOOLEAN等类型
      Category.USER_ERROR, // 错误类别为用户错误
      "0017", // 错误编号0017
      "Invalid column type. Table: %s; Column: %s; Type: %s", // 错误消息模板,包含表名、列名和错误的类型
      "", // 原因描述,当前为空
      ""), // 解决方案,当前为空
  ;

  private static final String COMPONENT_NAME = "DB-SCHEMA-LOADER"; // 组件名称常量,标识该错误属于DB-SCHEMA-LOADER组件,用于错误分类和追踪

  private final Category category; // 错误类别字段,标识错误的类型(如USER_ERROR、SYSTEM_ERROR等),继承自ScalarDbError接口
  private final String id; // 错误编号字段,唯一标识每个错误类型,格式为4位数字字符串,用于错误追踪和日志记录
  private final String message; // 错误消息字段,描述错误的具体信息,支持参数化格式(如%s),用于向用户展示
  private final String cause; // 错误原因字段,详细说明错误产生的根本原因,帮助开发者理解问题
  private final String solution; // 错误解决方案字段,提供解决该错误的建议或方法,帮助用户快速定位和解决问题

  SchemaLoaderError(Category category, String id, String message, String cause, String solution) { // 构造函数,初始化错误枚举实例,设置错误的所有属性
    validate(COMPONENT_NAME, category, id, message, cause, solution); // 调用父类或接口的验证方法,确保错误定义的完整性和正确性

    this.category = category; // 初始化错误类别字段
    this.id = id; // 初始化错误编号字段
    this.message = message; // 初始化错误消息字段
    this.cause = cause; // 初始化错误原因字段
    this.solution = solution; // 初始化错误解决方案字段
  }

  @Override // 重写接口方法注解,表示该方法实现了ScalarDbError接口的定义
  public String getComponentName() { // 获取组件名称方法,返回当前错误所属的组件名称
    return COMPONENT_NAME; // 返回常量组件名称"DB-SCHEMA-LOADER"
  }

  @Override // 重写接口方法注解
  public Category getCategory() { // 获取错误类别方法,返回当前错误的类别
    return category; // 返回错误类别字段
  }

  @Override // 重写接口方法注解
  public String getId() { // 获取错误编号方法,返回当前错误的唯一编号
    return id; // 返回错误编号字段
  }

  @Override // 重写接口方法注解
  public String getMessage() { // 获取错误消息方法,返回当前错误的描述消息
    return message; // 返回错误消息字段
  }

  @Override // 重写接口方法注解
  public String getCause() { // 获取错误原因方法,返回当前错误的根本原因描述
    return cause; // 返回错误原因字段
  }

  @Override // 重写接口方法注解
  public String getSolution() { // 获取错误解决方案方法,返回当前错误的解决建议
    return solution; // 返回错误解决方案字段
  }
}
