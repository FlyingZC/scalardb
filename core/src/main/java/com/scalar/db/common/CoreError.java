package com.scalar.db.common;

import com.scalar.db.common.error.Category;
import com.scalar.db.common.error.ScalarDbError;

public enum CoreError implements ScalarDbError { // 核心错误枚举类，定义了ScalarDB框架中所有核心错误类型，实现ScalarDbError接口以提供统一的错误信息结构

  //
  // Errors for the user error category
  //
  OPERATION_CHECK_ERROR_INDEX_ONLY_SINGLE_COLUMN_INDEX_SUPPORTED( // 用户错误：索引操作检查错误，仅支持单列索引
      Category.USER_ERROR, // 错误分类：用户错误
      "0000", // 错误代码
      "Only a single-column index is supported. Operation: %s", // 错误消息：仅支持单列索引
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_INDEX_NON_INDEXED_COLUMN_SPECIFIED( // 用户错误：索引操作检查错误，指定了非索引列
      Category.USER_ERROR, // 错误分类：用户错误
      "0001", // 错误代码
      "The column of the specified index key is not indexed. Operation: %s", // 错误消息：指定的索引键列未被索引
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_INDEX_INDEX_KEY_NOT_PROPERLY_SPECIFIED( // 用户错误：索引操作检查错误，索引键未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0002", // 错误代码
      "The index key is not properly specified. Operation: %s", // 错误消息：索引键未正确指定
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_INDEX_CLUSTERING_KEY_SPECIFIED( // 用户错误：索引操作检查错误，指定了聚类键
      Category.USER_ERROR, // 错误分类：用户错误
      "0003", // 错误代码
      "Clustering keys cannot be specified when using an index. Operation: %s", // 错误消息：使用索引时不能指定聚类键
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_INDEX_ORDERING_SPECIFIED( // 用户错误：索引操作检查错误，指定了排序
      Category.USER_ERROR, // 错误分类：用户错误
      "0004", // 错误代码
      "Orderings cannot be specified when using an index. Operation: %s", // 错误消息：使用索引时不能指定排序
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_LIMIT( // 用户错误：操作检查错误，limit参数错误
      Category.USER_ERROR, // 错误分类：用户错误
      "0005", // 错误代码
      "The limit cannot be negative. Operation: %s", // 错误消息：limit不能为负数
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_CROSS_PARTITION_SCAN( // 用户错误：操作检查错误，跨分区扫描未启用
      Category.USER_ERROR, // 错误分类：用户错误
      "0006", // 错误代码
      "Cross-partition scan is not enabled. Operation: %s", // 错误消息：跨分区扫描未启用
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_CROSS_PARTITION_SCAN_ORDERING( // 用户错误：操作检查错误，跨分区扫描排序未启用
      Category.USER_ERROR, // 错误分类：用户错误
      "0007", // 错误代码
      "Cross-partition scan ordering is not enabled. Operation: %s", // 错误消息：跨分区扫描排序未启用
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_CROSS_PARTITION_SCAN_FILTERING( // 用户错误：操作检查错误，跨分区扫描过滤未启用
      Category.USER_ERROR, // 错误分类：用户错误
      "0008", // 错误代码
      "Cross-partition scan filtering is not enabled. Operation: %s", // 错误消息：跨分区扫描过滤未启用
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_PROJECTION( // 用户错误：操作检查错误，指定的投影未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0009", // 错误代码
      "The specified projection is not found. Projection: %s, Operation: %s", // 错误消息：指定的投影未找到
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_CLUSTERING_KEY_BOUNDARY( // 用户错误：操作检查错误，聚类键边界未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0010", // 错误代码
      "The clustering key boundary is not properly specified. Operation: %s", // 错误消息：聚类键边界未正确指定
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_START_CLUSTERING_KEY( // 用户错误：操作检查错误，起始聚类键未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0011", // 错误代码
      "The start clustering key is not properly specified. Operation: %s", // 错误消息：起始聚类键未正确指定
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_END_CLUSTERING_KEY( // 用户错误：操作检查错误，结束聚类键未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0012", // 错误代码
      "The end clustering key is not properly specified. Operation: %s", // 错误消息：结束聚类键未正确指定
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_ORDERING_NOT_PROPERLY_SPECIFIED( // 用户错误：操作检查错误，排序未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0013", // 错误代码
      "Orderings are not properly specified. Operation: %s", // 错误消息：排序未正确指定
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_ORDERING_COLUMN_NOT_FOUND( // 用户错误：操作检查错误，指定的排序列未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0014", // 错误代码
      "The specified ordering column is not found. Ordering: %s, Operation: %s", // 错误消息：指定的排序列未找到
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_CONDITION( // 用户错误：操作检查错误，条件未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0015", // 错误代码
      "The condition is not properly specified. Operation: %s", // 错误消息：条件未正确指定
      "", // 错误原因
      ""), // 解决方案
  TABLE_NOT_FOUND(Category.USER_ERROR, "0016", "The table does not exist. Table: %s", "", ""), // 用户错误：表不存在
  OPERATION_CHECK_ERROR_INVALID_COLUMN( // 用户错误：操作检查错误，列值未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0017", // 错误代码
      "The column value is not properly specified. Column: %s, Operation: %s", // 错误消息：列值未正确指定
      "", // 错误原因
      ""), // 解决方案
  EMPTY_MUTATIONS_SPECIFIED(Category.USER_ERROR, "0018", "The mutations are empty", "", ""), // 用户错误：指定的变更操作为空
  OPERATION_CHECK_ERROR_MULTI_PARTITION_MUTATION( // 用户错误：操作检查错误，不支持跨多个分区的变更操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0019", // 错误代码
      "The storage does not support mutations across multiple partitions. Storage: %s; Mutations: %s", // 错误消息：存储不支持跨多个分区的变更操作
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_PARTITION_KEY( // 用户错误：操作检查错误，分区键未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0020", // 错误代码
      "The partition key is not properly specified. Operation: %s", // 错误消息：分区键未正确指定
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_CLUSTERING_KEY( // 用户错误：操作检查错误，聚类键未正确指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0021", // 错误代码
      "The clustering key is not properly specified. Operation: %s", // 错误消息：聚类键未正确指定
      "", // 错误原因
      ""), // 解决方案
  AUTH_NOT_ENABLED( // 用户错误：认证和授权功能未启用
      Category.USER_ERROR, // 错误分类：用户错误
      "0022", // 错误代码
      "The authentication and authorization feature is not enabled. To use this feature, you must enable it." // 错误消息：认证和授权功能未启用，要使用此功能必须启用它
          + " Note that this feature is supported only in the ScalarDB Enterprise edition", // 注意：此功能仅在ScalarDB企业版中支持
      "", // 错误原因
      ""), // 解决方案
  CONDITION_BUILD_ERROR_CONDITION_NOT_ALLOWED_FOR_PUT_IF( // 用户错误：条件构建错误，PutIf操作不允许使用此条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0023", // 错误代码
      "This condition is not allowed for the PutIf operation. Condition: %s", // 错误消息：PutIf操作不允许使用此条件
      "", // 错误原因
      ""), // 解决方案
  CONDITION_BUILD_ERROR_CONDITION_NOT_ALLOWED_FOR_DELETE_IF( // 用户错误：条件构建错误，DeleteIf操作不允许使用此条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0024", // 错误代码
      "This condition is not allowed for the DeleteIf operation. Condition: %s", // 错误消息：DeleteIf操作不允许使用此条件
      "", // 错误原因
      ""), // 解决方案
  LIKE_CHECK_ERROR_OPERATOR_MUST_BE_LIKE_OR_NOT_LIKE( // 用户错误：LIKE检查错误，操作符必须是LIKE或NOT_LIKE
      Category.USER_ERROR, // 错误分类：用户错误
      "0025", // 错误代码
      "Operator must be LIKE or NOT_LIKE. Operator: %s", // 错误消息：操作符必须是LIKE或NOT_LIKE
      "", // 错误原因
      ""), // 解决方案
  LIKE_CHECK_ERROR_ESCAPE_CHARACTER_MUST_BE_STRING_OF_SINGLE_CHARACTER_OR_EMPTY_STRING( // 用户错误：LIKE检查错误，转义字符必须是单字符字符串或空字符串
      Category.USER_ERROR, // 错误分类：用户错误
      "0026", // 错误代码
      "An escape character must be a string of a single character or an empty string", // 错误消息：转义字符必须是单字符字符串或空字符串
      "", // 错误原因
      ""), // 解决方案
  LIKE_CHECK_ERROR_LIKE_PATTERN_MUST_NOT_BE_NULL( // 用户错误：LIKE检查错误，LIKE模式不能为null
      Category.USER_ERROR, // 错误分类：用户错误
      "0027", // 错误代码
      "The LIKE pattern must not be null", // 错误消息：LIKE模式不能为null
      "", // 错误原因
      ""), // 解决方案
  LIKE_CHECK_ERROR_LIKE_PATTERN_MUST_NOT_INCLUDE_ONLY_ESCAPE_CHARACTER( // 用户错误：LIKE检查错误，LIKE模式不能只包含转义字符
      Category.USER_ERROR, // 错误分类：用户错误
      "0028", // 错误代码
      "The LIKE pattern must not include only an escape character", // 错误消息：LIKE模式不能只包含转义字符
      "", // 错误原因
      ""), // 解决方案
  LIKE_CHECK_ERROR_LIKE_PATTERN_MUST_NOT_END_WITH_ESCAPE_CHARACTER( // 用户错误：LIKE检查错误，LIKE模式不能以转义字符结尾
      Category.USER_ERROR, // 错误分类：用户错误
      "0029", // 错误代码
      "The LIKE pattern must not end with an escape character", // 错误消息：LIKE模式不能以转义字符结尾
      "", // 错误原因
      ""), // 解决方案
  COLUMN_NOT_FOUND(Category.USER_ERROR, "0030", "The column %s does not exist", "", ""), // 用户错误：列不存在
  GET_BUILD_ERROR_OPERATION_NOT_SUPPORTED_WHEN_GETTING_RECORDS_OF_DATABASE_WITHOUT_USING_INDEX( // 用户错误：Get构建错误，在不使用索引获取数据库记录时不支持此操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0031", // 错误代码
      "This operation is not supported when getting records of a database without using an index", // 错误消息：在不使用索引获取数据库记录时不支持此操作
      "", // 错误原因
      ""), // 解决方案
  GET_BUILD_ERROR_OPERATION_NOT_SUPPORTED_WHEN_GETTING_RECORDS_OF_DATABASE_USING_INDEX( // 用户错误：Get构建错误，在使用索引获取数据库记录时不支持此操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0032", // 错误代码
      "This operation is not supported when getting records of a database by using an index", // 错误消息：在使用索引获取数据库记录时不支持此操作
      "", // 错误原因
      ""), // 解决方案
  SCAN_BUILD_ERROR_OPERATION_NOT_SUPPORTED_WHEN_SCANNING_ALL_RECORDS_OF_DATABASE_OR_SCANNING_RECORDS_OF_DATABASE_USING_INDEX( // 用户错误：Scan构建错误，在扫描数据库所有记录或使用索引扫描记录时不支持此操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0033", // 错误代码
      "This operation is not supported when scanning all the records of a database " // 错误消息：在扫描数据库所有记录或使用索引扫描记录时不支持此操作
          + "or scanning records of a database by using an index",
      "", // 错误原因
      ""), // 解决方案
  SCAN_BUILD_ERROR_OPERATION_SUPPORTED_ONLY_WHEN_SCANNING_RECORDS_OF_DATABASE_USING_INDEX( // 用户错误：Scan构建错误，此操作仅在使用索引扫描数据库记录时支持
      Category.USER_ERROR, // 错误分类：用户错误
      "0034", // 错误代码
      "This operation is supported only when scanning records of a database by using an index", // 错误消息：此操作仅在使用索引扫描数据库记录时支持
      "", // 错误原因
      ""), // 解决方案
  SCAN_BUILD_ERROR_OPERATION_NOT_SUPPORTED_WHEN_SCANNING_RECORDS_OF_DATABASE_USING_INDEX( // 用户错误：Scan构建错误，在使用索引扫描数据库记录时不支持此操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0035", // 错误代码
      "This operation is not supported when scanning records of a database by using an index", // 错误消息：在使用索引扫描数据库记录时不支持此操作
      "", // 错误原因
      ""), // 解决方案
  SCAN_BUILD_ERROR_OPERATION_SUPPORTED_ONLY_WHEN_NO_CONDITIONS_ARE_SPECIFIED( // 用户错误：Scan构建错误，此操作仅在未指定条件时支持
      Category.USER_ERROR, // 错误分类：用户错误
      "0037", // 错误代码
      "This operation is supported only when no conditions are specified. " // 错误消息：此操作仅在未指定条件时支持
          + "If you want to modify a condition, please use clearConditions() to remove all existing conditions first", // 如果要修改条件，请使用clearConditions()先删除所有现有条件
      "", // 错误原因
      ""), // 解决方案
  TABLE_METADATA_BUILD_ERROR_NO_COLUMNS_SPECIFIED( // 用户错误：表元数据构建错误，未指定列
      Category.USER_ERROR, // 错误分类：用户错误
      "0038", // 错误代码
      "One or more columns must be specified", // 错误消息：必须指定一个或多个列
      "", // 错误原因
      ""), // 解决方案
  TABLE_METADATA_BUILD_ERROR_NO_PARTITION_KEYS_SPECIFIED( // 用户错误：表元数据构建错误，未指定分区键
      Category.USER_ERROR, // 错误分类：用户错误
      "0039", // 错误代码
      "One or more partition keys must be specified", // 错误消息：必须指定一个或多个分区键
      "", // 错误原因
      ""), // 解决方案
  TABLE_METADATA_BUILD_ERROR_PARTITION_KEY_COLUMN_DEFINITION_NOT_SPECIFIED( // 用户错误：表元数据构建错误，分区键列定义未指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0040", // 错误代码
      "The column definition must be specified since %s is specified as a partition key", // 错误消息：由于%s被指定为分区键，必须指定列定义
      "", // 错误原因
      ""), // 解决方案
  TABLE_METADATA_BUILD_ERROR_CLUSTERING_KEY_COLUMN_DEFINITION_NOT_SPECIFIED( // 用户错误：表元数据构建错误，聚类键列定义未指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0041", // 错误代码
      "The column definition must be specified since %s is specified as a clustering key", // 错误消息：由于%s被指定为聚类键，必须指定列定义
      "", // 错误原因
      ""), // 解决方案
  TRANSACTION_STATE_INSTANTIATION_ERROR_INVALID_ID( // 用户错误：事务状态实例化错误，ID无效
      Category.USER_ERROR, // 错误分类：用户错误
      "0042", // 错误代码
      "Invalid ID specified. ID: %d", // 错误消息：指定的ID无效
      "", // 错误原因
      ""), // 解决方案
  TRANSACTION_NOT_ACTIVE( // 用户错误：事务未激活
      Category.USER_ERROR, // 错误分类：用户错误
      "0043", // 错误代码
      "The transaction is not active. Status: %s", // 错误消息：事务未激活
      "", // 错误原因
      ""), // 解决方案
  TRANSACTION_ALREADY_COMMITTED( // 用户错误：事务已提交
      Category.USER_ERROR, // 错误分类：用户错误
      "0044", // 错误代码
      "The transaction has already been committed. Status: %s", // 错误消息：事务已提交
      "", // 错误原因
      ""), // 解决方案
  TRANSACTION_NOT_PREPARED( // 用户错误：事务未准备
      Category.USER_ERROR, // 错误分类：用户错误
      "0045", // 错误代码
      "The transaction has not been prepared. Status: %s", // 错误消息：事务未准备
      "", // 错误原因
      ""), // 解决方案
  TRANSACTION_NOT_PREPARED_OR_VALIDATED( // 用户错误：事务未准备或验证
      Category.USER_ERROR, // 错误分类：用户错误
      "0046", // 错误代码
      "The transaction has not been prepared or validated. Status: %s", // 错误消息：事务未准备或验证
      "", // 错误原因
      ""), // 解决方案
  TRANSACTION_ALREADY_EXISTS(Category.USER_ERROR, "0047", "The transaction already exists", "", ""), // 用户错误：事务已存在
  TRANSACTION_NOT_FOUND( // 用户错误：事务未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0048", // 错误代码
      "A transaction associated with the specified transaction ID is not found. " // 错误消息：未找到与指定事务ID关联的事务
          + "The transaction might have expired", // 事务可能已过期
      "", // 错误原因
      ""), // 解决方案
  SYSTEM_NAMESPACE_SPECIFIED( // 用户错误：指定了系统命名空间
      Category.USER_ERROR, // 错误分类：用户错误
      "0049", // 错误代码
      "%s is the system namespace name", // 错误消息：%s是系统命名空间名称
      "", // 错误原因
      ""), // 解决方案
  NAMESPACE_ALREADY_EXISTS( // 用户错误：命名空间已存在
      Category.USER_ERROR, // 错误分类：用户错误
      "0050", // 错误代码
      "The namespace already exists. Namespace: %s", // 错误消息：命名空间已存在
      "", // 错误原因
      ""), // 解决方案
  NAMESPACE_NOT_FOUND( // 用户错误：命名空间未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0051", // 错误代码
      "The namespace does not exist. Namespace: %s", // 错误消息：命名空间不存在
      "", // 错误原因
      ""), // 解决方案
  TABLE_ALREADY_EXISTS(Category.USER_ERROR, "0052", "The table already exists. Table: %s", "", ""), // 用户错误：表已存在
  NAMESPACE_NOT_EMPTY( // 用户错误：命名空间不为空
      Category.USER_ERROR, // 错误分类：用户错误
      "0053", // 错误代码
      "The namespace is not empty. Namespace: %s; Tables in the namespace: %s", // 错误消息：命名空间不为空
      "", // 错误原因
      ""), // 解决方案
  COLUMN_NOT_FOUND2( // 用户错误：列未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0054", // 错误代码
      "The column does not exist. Table: %s; Column: %s", // 错误消息：列不存在
      "", // 错误原因
      ""), // 解决方案
  INDEX_ALREADY_EXISTS( // 用户错误：索引已存在
      Category.USER_ERROR, // 错误分类：用户错误
      "0055", // 错误代码
      "The index already exists. Table: %s; Column: %s", // 错误消息：索引已存在
      "", // 错误原因
      ""), // 解决方案
  INDEX_NOT_FOUND( // 用户错误：索引未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0056", // 错误代码
      "The index does not exist. Table: %s; Column: %s", // 错误消息：索引不存在
      "", // 错误原因
      ""), // 解决方案
  COLUMN_ALREADY_EXISTS( // 用户错误：列已存在
      Category.USER_ERROR, // 错误分类：用户错误
      "0057", // 错误代码
      "The column already exists. Table: %s; Column: %s", // 错误消息：列已存在
      "", // 错误原因
      ""), // 解决方案
  OPERATION_DOES_NOT_HAVE_TARGET_NAMESPACE_OR_TABLE_NAME( // 用户错误：操作没有目标命名空间或表名
      Category.USER_ERROR, // 错误分类：用户错误
      "0058", // 错误代码
      "The operation does not have the target namespace or table name. Operation: %s", // 错误消息：操作没有目标命名空间或表名
      "", // 错误原因
      ""), // 解决方案
  CONFIG_UTILS_INVALID_NUMBER_FORMAT( // 用户错误：配置工具错误，数字格式无效
      Category.USER_ERROR, // 错误分类：用户错误
      "0059", // 错误代码
      "The specified value of the property '%s' is not a number. Value: %s", // 错误消息：属性'%s'的指定值不是数字
      "", // 错误原因
      ""), // 解决方案
  CONFIG_UTILS_INVALID_BOOLEAN_FORMAT( // 用户错误：配置工具错误，布尔格式无效
      Category.USER_ERROR, // 错误分类：用户错误
      "0060", // 错误代码
      "The specified value of the property '%s' is not a boolean. Value: %s", // 错误消息：属性'%s'的指定值不是布尔值
      "", // 错误原因
      ""), // 解决方案
  CONFIG_UTILS_READING_FILE_FAILED( // 用户错误：配置工具错误，读取文件失败
      Category.USER_ERROR, // 错误分类：用户错误
      "0061", // 错误代码
      "Reading the file failed. File: %s", // 错误消息：读取文件失败
      "", // 错误原因
      ""), // 解决方案
  CROSS_PARTITION_SCAN_MUST_BE_ENABLED_TO_USE_CROSS_PARTITION_SCAN_WITH_FILTERING_OR_ORDERING( // 用户错误：必须启用跨分区扫描才能使用带过滤或排序的跨分区扫描
      Category.USER_ERROR, // 错误分类：用户错误
      "0062", // 错误代码
      "The property 'scalar.db.cross_partition_scan.enabled' must be set to true " // 错误消息：必须将属性'scalar.db.cross_partition_scan.enabled'设置为true
          + "to use cross-partition scan with filtering or ordering", // 才能使用带过滤或排序的跨分区扫描
      "", // 错误原因
      ""), // 解决方案
  OUT_OF_RANGE_COLUMN_VALUE_FOR_BIGINT( // 用户错误：BigInt列值超出范围
      Category.USER_ERROR, // 错误分类：用户错误
      "0063", // 错误代码
      "This column value is out of range for BigInt. Value: %s", // 错误消息：此列值超出BigInt范围
      "", // 错误原因
      ""), // 解决方案
  KEY_BUILD_ERROR_UNSUPPORTED_TYPE( // 用户错误：键构建错误，不支持此类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0064", // 错误代码
      "This type is not supported. Name: %s, Type: %s", // 错误消息：不支持此类型
      "", // 错误原因
      ""), // 解决方案
  STORAGE_NOT_FOUND(Category.USER_ERROR, "0065", "Storage '%s' is not found", "", ""), // 用户错误：存储未找到
  TRANSACTION_MANAGER_NOT_FOUND(Category.USER_ERROR, "0066", "Transaction manager '%s' is not found", "", ""), // 用户错误：事务管理器未找到
  GET_OPERATION_USED_FOR_NON_EXACT_MATCH_SELECTION( // 用户错误：Get操作用于非精确匹配选择
      Category.USER_ERROR, // 错误分类：用户错误
      "0068", // 错误代码
      "Please use scan() for non-exact match selection. Operation: %s", // 错误消息：请使用scan()进行非精确匹配选择
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_IMPORT_NOT_SUPPORTED( // 用户错误：Cassandra不支持导入功能
      Category.USER_ERROR, // 错误分类：用户错误
      "0069", // 错误代码
      "Import-related functionality is not supported in Cassandra", // 错误消息：Cassandra不支持导入相关功能
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_NETWORK_STRATEGY_NOT_FOUND( // 用户错误：Cassandra网络策略未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0070", // 错误代码
      "The %s network strategy does not exist", // 错误消息：%s网络策略不存在
      "", // 错误原因
      ""), // 解决方案
  INVALID_CONTACT_PORT( // 用户错误：联系端口无效
      Category.USER_ERROR, // 错误分类：用户错误
      "0071", // 错误代码
      "The property 'scalar.db.contact_port' must be greater than or equal to zero", // 错误消息：属性'scalar.db.contact_port'必须大于或等于零
      "", // 错误原因
      ""), // 解决方案
  COSMOS_CLUSTERING_KEY_BLOB_TYPE_NOT_SUPPORTED( // 用户错误：Cosmos DB聚类键不支持BLOB类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0073", // 错误代码
      "The BLOB type is not supported for clustering keys in Cosmos DB. Column: %s", // 错误消息：Cosmos DB中聚类键不支持BLOB类型
      "", // 错误原因
      ""), // 解决方案
  COSMOS_IMPORT_NOT_SUPPORTED( // 用户错误：Cosmos DB不支持导入功能
      Category.USER_ERROR, // 错误分类：用户错误
      "0074", // 错误代码
      "Import-related functionality is not supported in Cosmos DB", // 错误消息：Cosmos DB不支持导入相关功能
      "", // 错误原因
      ""), // 解决方案
  INVALID_CONTACT_POINTS( // 用户错误：联系点无效
      Category.USER_ERROR, // 错误分类：用户错误
      "0075", // 错误代码
      "The property 'scalar.db.contact_points' must not be empty", // 错误消息：属性'scalar.db.contact_points'不能为空
      "", // 错误原因
      ""), // 解决方案
  COSMOS_CONDITION_OPERATION_NOT_SUPPORTED_FOR_BLOB_TYPE( // 用户错误：Cosmos DB中BLOB类型的条件操作不支持
      Category.USER_ERROR, // 错误分类：用户错误
      "0076", // 错误代码
      "Cosmos DB supports only EQ, NE, IS_NULL, and IS_NOT_NULL operations for the BLOB type in conditions. Mutation: %s", // 错误消息：Cosmos DB在条件中对BLOB类型仅支持EQ、NE、IS_NULL和IS_NOT_NULL操作
      "", // 错误原因
      ""), // 解决方案
  INVALID_CONSISTENCY_LEVEL( // 用户错误：一致性级别无效
      Category.USER_ERROR, // 错误分类：用户错误
      "0077", // 错误代码
      "The specified consistency level is not supported. Consistency level: %s", // 错误消息：不支持指定的一致性级别
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_ENCODER_0X00_BYTES_NOT_ACCEPTED_IN_BLOB_VALUES_IN_DESC_ORDER( // 用户错误：DynamoDB编码器，降序BLOB值中不接受0x00字节
      Category.USER_ERROR, // 错误分类：用户错误
      "0078", // 错误代码
      "0x00 bytes are not accepted in BLOB values in DESC order", // 错误消息：降序BLOB值中不接受0x00字节
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_ENCODER_CANNOT_ENCODE_TEXT_VALUE_CONTAINING_0X0000( // 用户错误：DynamoDB编码器无法编码包含\u0000的Text值
      Category.USER_ERROR, // 错误分类：用户错误
      "0079", // 错误代码
      "Cannot encode a Text value that contains '\\u0000'", // 错误消息：无法编码包含'\\u0000'的Text值
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_INDEX_COLUMN_CANNOT_BE_SET_TO_NULL_OR_EMPTY( // 用户错误：DynamoDB索引列不能设置为null或空值
      Category.USER_ERROR, // 错误分类：用户错误
      "0081", // 错误代码
      "An index column cannot be set to null or an empty value for Text or Blob in DynamoDB. Operation: %s", // 错误消息：在DynamoDB中，Text或Blob的索引列不能设置为null或空值
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_CONDITION_OPERATION_NOT_SUPPORTED_FOR_BOOLEAN_TYPE( // 用户错误：DynamoDB中BOOLEAN类型的条件操作不支持
      Category.USER_ERROR, // 错误分类：用户错误
      "0082", // 错误代码
      "DynamoDB supports only EQ, NE, IS_NULL, and IS_NOT_NULL operations for the BOOLEAN type in conditions. Mutation: %s", // 错误消息：DynamoDB在条件中对BOOLEAN类型仅支持EQ、NE、IS_NULL和IS_NOT_NULL操作
      "", // 错误原因
      ""), // 解决方案
  MULTI_STORAGE_NESTED_MULTI_STORAGE_DEFINITION_NOT_SUPPORTED( // 用户错误：不支持嵌套多存储定义
      Category.USER_ERROR, // 错误分类：用户错误
      "0083", // 错误代码
      "Nested multi-storage definitions are not supported. Storage: %s", // 错误消息：不支持嵌套多存储定义
      "", // 错误原因
      ""), // 解决方案
  MULTI_STORAGE_STORAGE_NOT_FOUND( // 用户错误：多存储中存储未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0084", // 错误代码
      "Storage not found. Storage: %s", // 错误消息：存储未找到
      "", // 错误原因
      ""), // 解决方案
  JDBC_SQLITE_NAMESPACE_NAME_NOT_ACCEPTABLE( // 用户错误：SQLite中命名空间名称不可接受
      Category.USER_ERROR, // 错误分类：用户错误
      "0085", // 错误代码
      "The namespace name is not acceptable in SQLite. Namespace: %s", // 错误消息：SQLite中命名空间名称不可接受
      "", // 错误原因
      ""), // 解决方案
  JDBC_SQLITE_TABLE_NAME_NOT_ACCEPTABLE( // 用户错误：SQLite中表名不可接受
      Category.USER_ERROR, // 错误分类：用户错误
      "0086", // 错误代码
      "The table name is not acceptable in SQLite. Table: %s", // 错误消息：SQLite中表名不可接受
      "", // 错误原因
      ""), // 解决方案
  JDBC_SQLITE_IMPORT_NOT_SUPPORTED( // 用户错误：SQLite不支持导入
      Category.USER_ERROR, // 错误分类：用户错误
      "0087", // 错误代码
      "Importing tables is not allowed in SQLite", // 错误消息：SQLite不允许导入表
      "", // 错误原因
      ""), // 解决方案
  JDBC_IMPORT_TABLE_WITHOUT_PRIMARY_KEY( // 用户错误：JDBC导入表没有主键
      Category.USER_ERROR, // 错误分类：用户错误
      "0088", // 错误代码
      "The %s table must have a primary key", // 错误消息：%s表必须有主键
      "", // 错误原因
      ""), // 解决方案
  JDBC_RDB_ENGINE_NOT_SUPPORTED( // 用户错误：JDBC RDB引擎不支持
      Category.USER_ERROR, // 错误分类：用户错误
      "0089", // 错误代码
      "The RDB engine is not supported. JDBC connection URL: %s", // 错误消息：不支持此RDB引擎
      "", // 错误原因
      ""), // 解决方案
  JDBC_IMPORT_DATA_TYPE_WITH_SIZE_NOT_SUPPORTED( // 用户错误：JDBC导入不支持带大小的数据类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0090", // 错误代码
      "Data type %s(%d) is not supported: %s", // 错误消息：不支持数据类型%s(%d)
      "", // 错误原因
      ""), // 解决方案
  JDBC_IMPORT_DATA_TYPE_NOT_SUPPORTED( // 用户错误：JDBC导入不支持此数据类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0091", // 错误代码
      "Data type %s is not supported: %s", // 错误消息：不支持数据类型%s
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_GETTING_TRANSACTION_STATE_NOT_SUPPORTED( // 用户错误：JDBC事务不支持获取事务状态
      Category.USER_ERROR, // 错误分类：用户错误
      "0092", // 错误代码
      "Getting a transaction state is not supported in JDBC transactions", // 错误消息：JDBC事务不支持获取事务状态
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_ROLLING_BACK_TRANSACTION_NOT_SUPPORTED( // 用户错误：JDBC事务不支持回滚事务
      Category.USER_ERROR, // 错误分类：用户错误
      "0093", // 错误代码
      "Rolling back a transaction is not supported in JDBC transactions", // 错误消息：JDBC事务不支持回滚事务
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_COORDINATOR_TABLES_ALREADY_EXIST( // 用户错误：共识提交协调器表已存在
      Category.USER_ERROR, // 错误分类：用户错误
      "0094", // 错误代码
      "Coordinator tables already exist", // 错误消息：协调器表已存在
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_COORDINATOR_TABLES_NOT_FOUND( // 用户错误：共识提交协调器表未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0095", // 错误代码
      "Coordinator tables do not exist", // 错误消息：协调器表不存在
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_COORDINATOR_NAMESPACE_SPECIFIED( // 用户错误：共识提交协调器命名空间已指定
      Category.USER_ERROR, // 错误分类：用户错误
      "0096", // 错误代码
      "The namespace %s is reserved. Any operations on this namespace are not allowed", // 错误消息：命名空间%s已被保留，不允许对此命名空间进行任何操作
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_MUTATING_TRANSACTION_METADATA_COLUMNS_NOT_ALLOWED( // 用户错误：共识提交不允许变更事务元数据列
      Category.USER_ERROR, // 错误分类：用户错误
      "0097", // 错误代码
      "Mutating transaction metadata columns is not allowed. Table: %s; Column: %s", // 错误消息：不允许变更事务元数据列
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONDITION_NOT_ALLOWED_ON_PUT( // 用户错误：共识提交Put操作不允许使用此条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0098", // 错误代码
      "A %s condition is not allowed on Put operations", // 错误消息：Put操作不允许使用%s条件
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONDITION_NOT_ALLOWED_ON_DELETE( // 用户错误：共识提交Delete操作不允许使用此条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0099", // 错误代码
      "A %s condition is not allowed on Delete operations", // 错误消息：Delete操作不允许使用%s条件
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONDITION_NOT_ALLOWED_TO_TARGET_TRANSACTION_METADATA_COLUMNS( // 用户错误：共识提交条件不允许针对事务元数据列
      Category.USER_ERROR, // 错误分类：用户错误
      "0100", // 错误代码
      "The condition is not allowed to target transaction metadata columns. Table: %s; Column: %s", // 错误消息：条件不允许针对事务元数据列
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_COLUMN_RESERVED_AS_TRANSACTION_METADATA( // 用户错误：共识提交列保留为事务元数据
      Category.USER_ERROR, // 错误分类：用户错误
      "0101", // 错误代码
      "The column '%s' is reserved as transaction metadata", // 错误消息：列'%s'保留为事务元数据
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_BEFORE_PREFIXED_COLUMN_FOR_NON_PRIMARY_KEY_RESERVED_AS_TRANSACTION_METADATA( // 用户错误：共识提交非主键的before_前缀列保留为事务元数据
      Category.USER_ERROR, // 错误分类：用户错误
      "0102", // 错误代码
      "Non-primary key columns with the 'before_' prefix, '%s', are reserved as transaction metadata", // 错误消息：带有'before_'前缀的非主键列'%s'保留为事务元数据
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_PUT_CANNOT_HAVE_CONDITION_WHEN_TARGET_RECORD_UNREAD_AND_IMPLICIT_PRE_READ_DISABLED( // 用户错误：共识提交Put在目标记录未读取且禁用隐式预读时不能有条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0103", // 错误代码
      "Put cannot have a condition when the target record is unread and implicit pre-read is disabled." // 错误消息：当目标记录未读取且禁用隐式预读时，Put不能有条件
          + " Please read the target record beforehand or enable implicit pre-read: %s", // 请预先读取目标记录或启用隐式预读
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_WRITING_ALREADY_DELETED_DATA_NOT_ALLOWED( // 用户错误：共识提交不允许写入已删除的数据
      Category.USER_ERROR, // 错误分类：用户错误
      "0104", // 错误代码
      "Writing data already-deleted by the same transaction is not allowed", // 错误消息：不允许写入已被同一事务删除的数据
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_SCANNING_ALREADY_WRITTEN_OR_DELETED_DATA_NOT_ALLOWED( // 用户错误：共识提交不允许扫描已写入或已删除的数据
      Category.USER_ERROR, // 错误分类：用户错误
      "0106", // 错误代码
      "Scanning data already-written or already-deleted by the same transaction is not allowed", // 错误消息：不允许扫描已被同一事务写入或删除的数据
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_TRANSACTION_NOT_VALIDATED_IN_SERIALIZABLE( // 用户错误：共识提交在可序列化隔离级别下事务未验证
      Category.USER_ERROR, // 错误分类：用户错误
      "0107", // 错误代码
      "The transaction is not validated. When using the SERIALIZABLE isolation level," // 错误消息：事务未验证。使用SERIALIZABLE隔离级别时
          + " you need to call validate() before calling commit()", // 需要在调用commit()之前调用validate()
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_BATCH_SIZE_EXCEEDED( // 用户错误：DynamoDB批大小超出限制
      Category.USER_ERROR, // 错误分类：用户错误
      "0108", // 错误代码
      "DynamoDB cannot batch more than 100 mutations at once", // 错误消息：DynamoDB一次不能批量处理超过100个变更操作
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_UNSUPPORTED_MUTATION_TYPE( // 用户错误：操作检查错误，不支持此变更类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0126", // 错误代码
      "The mutation type is not supported. Only the Put or Delete type is supported. Mutation: %s", // 错误消息：不支持此变更类型，仅支持Put或Delete类型
      "", // 错误原因
      ""), // 解决方案
  CONDITION_BUILD_ERROR_CONDITION_NOT_ALLOWED_FOR_UPDATE_IF( // 用户错误：条件构建错误，UpdateIf操作不允许使用此条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0127", // 错误代码
      "This condition is not allowed for the UpdateIf operation. Condition: %s", // 错误消息：UpdateIf操作不允许使用此条件
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_CROSS_PARTITION_SCAN_WITH_ORDERING_NOT_SUPPORTED( // 用户错误：Cassandra不支持带排序的跨分区扫描
      Category.USER_ERROR, // 错误分类：用户错误
      "0128", // 错误代码
      "Cross-partition scan with ordering is not supported in Cassandra", // 错误消息：Cassandra不支持带排序的跨分区扫描
      "", // 错误原因
      ""), // 解决方案
  COSMOS_CROSS_PARTITION_SCAN_WITH_ORDERING_NOT_SUPPORTED( // 用户错误：Cosmos DB不支持带排序的跨分区扫描
      Category.USER_ERROR, // 错误分类：用户错误
      "0129", // 错误代码
      "Cross-partition scan with ordering is not supported in Cosmos DB", // 错误消息：Cosmos DB不支持带排序的跨分区扫描
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_CROSS_PARTITION_SCAN_WITH_ORDERING_NOT_SUPPORTED( // 用户错误：DynamoDB不支持带排序的跨分区扫描
      Category.USER_ERROR, // 错误分类：用户错误
      "0130", // 错误代码
      "Cross-partition scan with ordering is not supported in DynamoDB", // 错误消息：DynamoDB不支持带排序的跨分区扫描
      "", // 错误原因
      ""), // 解决方案
  SINGLE_CRUD_OPERATION_TRANSACTION_GETTING_TRANSACTION_STATE_NOT_SUPPORTED( // 用户错误：单CRUD操作事务不支持获取事务状态
      Category.USER_ERROR, // 错误分类：用户错误
      "0136", // 错误代码
      "Getting a transaction state is not supported in single CRUD operation transactions", // 错误消息：单CRUD操作事务不支持获取事务状态
      "", // 错误原因
      ""), // 解决方案
  SINGLE_CRUD_OPERATION_TRANSACTION_ROLLING_BACK_TRANSACTION_NOT_SUPPORTED( // 用户错误：单CRUD操作事务不支持回滚事务
      Category.USER_ERROR, // 错误分类：用户错误
      "0137", // 错误代码
      "Rolling back a transaction is not supported in single CRUD operation transactions", // 错误消息：单CRUD操作事务不支持回滚事务
      "", // 错误原因
      ""), // 解决方案
  SINGLE_CRUD_OPERATION_TRANSACTION_MULTIPLE_MUTATIONS_NOT_SUPPORTED( // 用户错误：单CRUD操作事务不支持多个变更操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0138", // 错误代码
      "Multiple mutations are not supported in single CRUD operation transactions", // 错误消息：单CRUD操作事务不支持多个变更操作
      "", // 错误原因
      ""), // 解决方案
  SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED( // 用户错误：单CRUD操作事务不允许开始事务
      Category.USER_ERROR, // 错误分类：用户错误
      "0139", // 错误代码
      "Beginning a transaction is not allowed in single CRUD operation transactions", // 错误消息：单CRUD操作事务不允许开始事务
      "", // 错误原因
      ""), // 解决方案
  SINGLE_CRUD_OPERATION_TRANSACTION_RESUMING_TRANSACTION_NOT_ALLOWED( // 用户错误：单CRUD操作事务不允许恢复事务
      Category.USER_ERROR, // 错误分类：用户错误
      "0140", // 错误代码
      "Resuming a transaction is not allowed in single CRUD operation transactions", // 错误消息：单CRUD操作事务不允许恢复事务
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_GROUP_COMMIT_WITH_TWO_PHASE_COMMIT_INTERFACE_NOT_ALLOWED( // 用户错误：共识提交不允许在两阶段提交接口上使用组提交功能
      Category.USER_ERROR, // 错误分类：用户错误
      "0141", // 错误代码
      "Using the group commit feature on the Coordinator table with a two-phase commit interface is not allowed", // 错误消息：不允许在两阶段提交接口上对协调器表使用组提交功能
      "", // 错误原因
      ""), // 解决方案
  GET_BUILD_ERROR_OPERATION_SUPPORTED_ONLY_WHEN_NO_CONDITIONS_ARE_SPECIFIED( // 用户错误：Get构建错误，此操作仅在未指定条件时支持
      Category.USER_ERROR, // 错误分类：用户错误
      "0142", // 错误代码
      "This operation is supported only when no conditions are specified. " // 错误消息：此操作仅在未指定条件时支持
          + "If you want to modify a condition, please use clearConditions() to remove all existing conditions first", // 如果要修改条件，请使用clearConditions()先删除所有现有条件
      "", // 错误原因
      ""), // 解决方案
  ENCRYPTION_NOT_ENABLED( // 用户错误：加密功能未启用
      Category.USER_ERROR, // 错误分类：用户错误
      "0143", // 错误代码
      "The encryption feature is not enabled. To encrypt data at rest, you must enable this feature." // 错误消息：加密功能未启用，要加密静态数据必须启用此功能
          + " Note that this feature is supported only in the ScalarDB Enterprise edition", // 注意：此功能仅在ScalarDB企业版中支持
      "", // 错误原因
      ""), // 解决方案
  INVALID_VARIABLE_KEY_COLUMN_SIZE( // 用户错误：可变键列大小无效
      Category.USER_ERROR, // 错误分类：用户错误
      "0144", // 错误代码
      "The variable key column size must be greater than or equal to 64", // 错误消息：可变键列大小必须大于或等于64
      "", // 错误原因
      ""), // 解决方案
  COSMOS_PRIMARY_KEY_CONTAINS_ILLEGAL_CHARACTER( // 用户错误：Cosmos DB主键包含非法字符
      Category.USER_ERROR, // 错误分类：用户错误
      "0145", // 错误代码
      "The value of the column %s in the primary key contains an illegal character. " // 错误消息：主键中列%s的值包含非法字符
          + "Primary-key columns must not contain any of the following characters in Cosmos DB: ':', '/', '\\', '#', '?'. Value: %s", // Cosmos DB中主键列不能包含以下任何字符：':', '/', '\\', '#', '?'
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_INSERTING_ALREADY_WRITTEN_DATA_NOT_ALLOWED( // 用户错误：共识提交不允许插入已写入的数据
      Category.USER_ERROR, // 错误分类：用户错误
      "0146", // 错误代码
      "Inserting data already-written by the same transaction is not allowed", // 错误消息：不允许插入已被同一事务写入的数据
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_DELETING_ALREADY_INSERTED_DATA_NOT_ALLOWED( // 用户错误：共识提交不允许删除已插入的数据
      Category.USER_ERROR, // 错误分类：用户错误
      "0147", // 错误代码
      "Deleting data already-inserted by the same transaction is not allowed", // 错误消息：不允许删除已被同一事务插入的数据
      "", // 错误原因
      ""), // 解决方案
  ABAC_NOT_ENABLED( // 用户错误：基于属性的访问控制功能未启用
      Category.USER_ERROR, // 错误分类：用户错误
      "0152", // 错误代码
      "The attribute-based access control feature is not enabled. To use this feature, you must enable it." // 错误消息：基于属性的访问控制功能未启用，要使用此功能必须启用它
          + " Note that this feature is supported only in the ScalarDB Enterprise edition", // 注意：此功能仅在ScalarDB企业版中支持
      "", // 错误原因
      ""), // 解决方案
  OUT_OF_RANGE_COLUMN_VALUE_FOR_DATE( // 用户错误：DATE列值超出范围
      Category.USER_ERROR, // 错误分类：用户错误
      "0158", // 错误代码
      "This DATE column value is out of the valid range. It must be between 1000-01-01 and 9999-12-12. Value: %s", // 错误消息：此DATE列值超出有效范围，必须在1000-01-01和9999-12-12之间
      "", // 错误原因
      ""), // 解决方案
  SUBMICROSECOND_PRECISION_NOT_SUPPORTED_FOR_TIME( // 用户错误：TIME列值精度不能短于一微秒
      Category.USER_ERROR, // 错误分类：用户错误
      "0159", // 错误代码
      "This TIME column value precision cannot be shorter than one microsecond. Value: %s", // 错误消息：此TIME列值精度不能短于一微秒
      "", // 错误原因
      ""), // 解决方案
  OUT_OF_RANGE_COLUMN_VALUE_FOR_TIMESTAMP( // 用户错误：TIMESTAMP列值超出范围
      Category.USER_ERROR, // 错误分类：用户错误
      "0160", // 错误代码
      "This TIMESTAMP column value is out of the valid range." // 错误消息：此TIMESTAMP列值超出有效范围
          + " It must be between 1000-01-01T00:00:00.000 and 9999-12-31T23:59:59.999. Value: %s", // 必须在1000-01-01T00:00:00.000和9999-12-31T23:59:59.999之间
      "", // 错误原因
      ""), // 解决方案
  SUBMILLISECOND_PRECISION_NOT_SUPPORTED_FOR_TIMESTAMP( // 用户错误：TIMESTAMP列值精度不能短于一毫秒
      Category.USER_ERROR, // 错误分类：用户错误
      "0161", // 错误代码
      "This TIMESTAMP column value precision cannot be shorter than one millisecond. Value: %s", // 错误消息：此TIMESTAMP列值精度不能短于一毫秒
      "", // 错误原因
      ""), // 解决方案
  OUT_OF_RANGE_COLUMN_VALUE_FOR_TIMESTAMPTZ( // 用户错误：TIMESTAMPTZ列值超出范围
      Category.USER_ERROR, // 错误分类：用户错误
      "0162", // 错误代码
      "This TIMESTAMPTZ column value is out of the valid range." // 错误消息：此TIMESTAMPTZ列值超出有效范围
          + " It must be between 1000-01-01T00:00:00.000Z to 9999-12-31T23:59:59.999Z. Value: %s", // 必须在1000-01-01T00:00:00.000Z到9999-12-31T23:59:59.999Z之间
      "", // 错误原因
      ""), // 解决方案
  SUBMILLISECOND_PRECISION_NOT_SUPPORTED_FOR_TIMESTAMPTZ( // 用户错误：TIMESTAMPTZ列值精度不能短于一毫秒
      Category.USER_ERROR, // 错误分类：用户错误
      "0163", // 错误代码
      "This TIMESTAMPTZ column value precision cannot be shorter than one millisecond. Value: %s", // 错误消息：此TIMESTAMPTZ列值精度不能短于一毫秒
      "", // 错误原因
      ""), // 解决方案
  JDBC_IMPORT_DATA_TYPE_OVERRIDE_NOT_SUPPORTED( // 用户错误：JDBC导入不支持数据类型覆盖
      Category.USER_ERROR, // 错误分类：用户错误
      "0164", // 错误代码
      "The underlying-storage data type %s is not supported as the ScalarDB %s data type: %s", // 错误消息：底层存储数据类型%s不支持作为ScalarDB %s数据类型
      "", // 错误原因
      ""), // 解决方案
  REPLICATION_NOT_ENABLED( // 用户错误：复制功能未启用
      Category.USER_ERROR, // 错误分类：用户错误
      "0188", // 错误代码
      "The replication feature is not enabled. To use this feature, you must enable it." // 错误消息：复制功能未启用，要使用此功能必须启用它
          + " Note that this feature is supported only in the ScalarDB Enterprise edition", // 注意：此功能仅在ScalarDB企业版中支持
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_SCANNER_NOT_CLOSED( // 用户错误：共识提交扫描器未关闭
      Category.USER_ERROR, // 错误分类：用户错误
      "0205", // 错误代码
      "Some scanners were not closed. All scanners must be closed before committing the transaction", // 错误消息：某些扫描器未关闭，提交事务前必须关闭所有扫描器
      "", // 错误原因
      ""), // 解决方案
  TWO_PHASE_CONSENSUS_COMMIT_SCANNER_NOT_CLOSED( // 用户错误：两阶段共识提交扫描器未关闭
      Category.USER_ERROR, // 错误分类：用户错误
      "0206", // 错误代码
      "Some scanners were not closed. All scanners must be closed before preparing the transaction", // 错误消息：某些扫描器未关闭，准备事务前必须关闭所有扫描器
      "", // 错误原因
      ""), // 解决方案
  MUTATION_NOT_ALLOWED_IN_READ_ONLY_TRANSACTION( // 用户错误：只读事务中不允许变更操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0211", // 错误代码
      "Mutations are not allowed in read-only transactions. Transaction ID: %s", // 错误消息：只读事务中不允许变更操作
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_MULTI_RECORD_MUTATION( // 用户错误：操作检查错误，不支持跨多条记录的变更操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0212", // 错误代码
      "The storage does not support mutations across multiple records. Storage: %s; Mutations: %s", // 错误消息：存储不支持跨多条记录的变更操作
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_MULTI_TABLE_MUTATION( // 用户错误：操作检查错误，不支持跨多个表的变更操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0213", // 错误代码
      "The storage does not support mutations across multiple tables. Storage: %s; Mutations: %s", // 错误消息：存储不支持跨多个表的变更操作
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_MULTI_NAMESPACE_MUTATION( // 用户错误：操作检查错误，不支持跨多个命名空间的变更操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0214", // 错误代码
      "The storage does not support mutations across multiple namespaces. Storage: %s; Mutations: %s", // 错误消息：存储不支持跨多个命名空间的变更操作
      "", // 错误原因
      ""), // 解决方案
  OPERATION_CHECK_ERROR_MULTI_STORAGE_MUTATION( // 用户错误：操作检查错误，不允许跨多个存储的变更操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0215", // 错误代码
      "Mutations across multiple storages are not allowed. Mutations: %s", // 错误消息：不允许跨多个存储的变更操作
      "", // 错误原因
      ""), // 解决方案
  DROP_PRIMARY_KEY_COLUMN_NOT_SUPPORTED( // 用户错误：不支持删除主键列
      Category.USER_ERROR, // 错误分类：用户错误
      "0216", // 错误代码
      "Primary key columns cannot be dropped. Table: %s; Column: %s", // 错误消息：不能删除主键列
      "", // 错误原因
      ""), // 解决方案
  COSMOS_DROP_COLUMN_NOT_SUPPORTED( // 用户错误：Cosmos DB不支持删除列
      Category.USER_ERROR, // 错误分类：用户错误
      "0217", // 错误代码
      "Cosmos DB does not support the feature for dropping columns", // 错误消息：Cosmos DB不支持删除列功能
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_DROP_COLUMN_NOT_SUPPORTED( // 用户错误：DynamoDB不支持删除列
      Category.USER_ERROR, // 错误分类：用户错误
      "0218", // 错误代码
      "DynamoDB does not support the feature for dropping columns", // 错误消息：DynamoDB不支持删除列功能
      "", // 错误原因
      ""), // 解决方案
  COSMOS_RENAME_COLUMN_NOT_SUPPORTED( // 用户错误：Cosmos DB不支持重命名列
      Category.USER_ERROR, // 错误分类：用户错误
      "0219", // 错误代码
      "Cosmos DB does not support the feature for renaming columns", // 错误消息：Cosmos DB不支持重命名列功能
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_RENAME_COLUMN_NOT_SUPPORTED( // 用户错误：DynamoDB不支持重命名列
      Category.USER_ERROR, // 错误分类：用户错误
      "0220", // 错误代码
      "DynamoDB does not support the feature for renaming columns", // 错误消息：DynamoDB不支持重命名列功能
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_RENAME_NON_PRIMARY_KEY_COLUMN_NOT_SUPPORTED( // 用户错误：Cassandra不支持重命名非主键列
      Category.USER_ERROR, // 错误分类：用户错误
      "0221", // 错误代码
      "Cassandra does not support renaming non-primary key columns", // 错误消息：Cassandra不支持重命名非主键列
      "", // 错误原因
      ""), // 解决方案
  JDBC_DB2_RENAME_PRIMARY_OR_INDEX_KEY_COLUMN_NOT_SUPPORTED( // 用户错误：Db2不支持重命名主键或索引键列
      Category.USER_ERROR, // 错误分类：用户错误
      "0222", // 错误代码
      "Db2 does not support renaming primary key or index key columns", // 错误消息：Db2不支持重命名主键或索引键列
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_IMPORT_NOT_SUPPORTED( // 用户错误：DynamoDB不支持导入功能
      Category.USER_ERROR, // 错误分类：用户错误
      "0223", // 错误代码
      "Import-related functionality is not supported in DynamoDB", // 错误消息：DynamoDB不支持导入相关功能
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_PARTITION_KEY_BLOB_TYPE_NOT_SUPPORTED( // 用户错误：DynamoDB分区键仅最后一列支持BLOB类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0224", // 错误代码
      "The BLOB type is supported only for the last column in the partition key in DynamoDB. Column: %s", // 错误消息：DynamoDB中分区键仅最后一列支持BLOB类型
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_CLUSTERING_KEY_BLOB_TYPE_NOT_SUPPORTED( // 用户错误：DynamoDB聚类键不支持BLOB类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0225", // 错误代码
      "The BLOB type is not supported for clustering keys in DynamoDB. Column: %s", // 错误消息：DynamoDB中聚类键不支持BLOB类型
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_INDEX_COLUMN_BOOLEAN_TYPE_NOT_SUPPORTED( // 用户错误：DynamoDB索引列不支持BOOLEAN类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0226", // 错误代码
      "The BOOLEAN type is not supported for index columns in DynamoDB. Column: %s", // 错误消息：DynamoDB中索引列不支持BOOLEAN类型
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_TIMESTAMP_TYPE_NOT_SUPPORTED( // 用户错误：Cassandra不支持TIMESTAMP类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0227", // 错误代码
      "The TIMESTAMP type is not supported in Cassandra. Column: %s", // 错误消息：Cassandra不支持TIMESTAMP类型
      "", // 错误原因
      ""), // 解决方案
  JDBC_DB2_INDEX_OR_KEY_ON_BLOB_COLUMN_NOT_SUPPORTED( // 用户错误：Db2不支持在BLOB列上创建索引或键
      Category.USER_ERROR, // 错误分类：用户错误
      "0228", // 错误代码
      "With Db2, using a BLOB column as partition key, clustering key or secondary index is not supported.", // 错误消息：在Db2中，不支持将BLOB列用作分区键、聚类键或二级索引
      "", // 错误原因
      ""), // 解决方案
  JDBC_DB2_CROSS_PARTITION_SCAN_ORDERING_ON_BLOB_COLUMN_NOT_SUPPORTED( // 用户错误：Db2不支持在跨分区扫描中对BLOB列设置排序
      Category.USER_ERROR, // 错误分类：用户错误
      "0229", // 错误代码
      "With Db2, setting an ordering on a BLOB column when using a cross partition scan operation is not supported. Ordering: %s", // 错误消息：在Db2中，使用跨分区扫描操作时不支持对BLOB列设置排序
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_RENAME_TABLE_NOT_SUPPORTED( // 用户错误：Cassandra不支持重命名表
      Category.USER_ERROR, // 错误分类：用户错误
      "0230", // 错误代码
      "Renaming tables is not supported in Cassandra", // 错误消息：Cassandra不支持重命名表
      "", // 错误原因
      ""), // 解决方案
  COSMOS_RENAME_TABLE_NOT_SUPPORTED( // 用户错误：Cosmos DB不支持重命名表
      Category.USER_ERROR, // 错误分类：用户错误
      "0231", // 错误代码
      "Renaming tables is not supported in Cosmos DB", // 错误消息：Cosmos DB不支持重命名表
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_RENAME_TABLE_NOT_SUPPORTED( // 用户错误：DynamoDB不支持重命名表
      Category.USER_ERROR, // 错误分类：用户错误
      "0232", // 错误代码
      "Renaming tables is not supported in DynamoDB", // 错误消息：DynamoDB不支持重命名表
      "", // 错误原因
      ""), // 解决方案
  ALTER_PRIMARY_OR_INDEX_KEY_COLUMN_TYPE_NOT_SUPPORTED( // 用户错误：不支持修改主键或索引键列类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0233", // 错误代码
      "Altering primary key or index key column types is not supported. Table: %s; Column: %s", // 错误消息：不支持修改主键或索引键列类型
      "", // 错误原因
      ""), // 解决方案
  INVALID_COLUMN_TYPE_CONVERSION( // 用户错误：列类型转换无效
      Category.USER_ERROR, // 错误分类：用户错误
      "0234", // 错误代码
      "Invalid column type conversion from %s to %s. Column: %s", // 错误消息：从%s到%s的列类型转换无效
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_ALTER_COLUMN_TYPE_NOT_SUPPORTED( // 用户错误：Cassandra不支持修改列类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0235", // 错误代码
      "Cassandra does not support the feature for altering column types", // 错误消息：Cassandra不支持修改列类型功能
      "", // 错误原因
      ""), // 解决方案
  COSMOS_ALTER_COLUMN_TYPE_NOT_SUPPORTED( // 用户错误：Cosmos DB不支持修改列类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0236", // 错误代码
      "Cosmos DB does not support the feature for altering column types", // 错误消息：Cosmos DB不支持修改列类型功能
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_ALTER_COLUMN_TYPE_NOT_SUPPORTED( // 用户错误：DynamoDB不支持修改列类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0237", // 错误代码
      "DynamoDB does not support the feature for altering column types", // 错误消息：DynamoDB不支持修改列类型功能
      "", // 错误原因
      ""),
  JDBC_SQLITE_ALTER_COLUMN_TYPE_NOT_SUPPORTED( // 用户错误：SQLite不支持修改列类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0238", // 错误代码
      "SQLite does not support the feature for altering column types", // 错误消息：SQLite不支持修改列类型功能
      "", // 错误原因
      ""), // 解决方案
  JDBC_ORACLE_UNSUPPORTED_COLUMN_TYPE_CONVERSION( // 用户错误：Oracle不支持此列类型转换
      Category.USER_ERROR, // 错误分类：用户错误
      "0239", // 错误代码
      "Oracle does not support column type conversion from %s to %s", // 错误消息：Oracle不支持从%s到%s的列类型转换
      "", // 错误原因
      ""), // 解决方案
  JDBC_DB2_UNSUPPORTED_COLUMN_TYPE_CONVERSION( // 用户错误：Db2不支持此列类型转换
      Category.USER_ERROR, // 错误分类：用户错误
      "0240", // 错误代码
      "Db2 does not support column type conversion from %s to %s", // 错误消息：Db2不支持从%s到%s的列类型转换
      "", // 错误原因
      ""), // 解决方案
  EMPTY_OPERATIONS_SPECIFIED(Category.USER_ERROR, "0241", "The operations are empty", "", ""), // 用户错误：指定的操作为空
  SINGLE_CRUD_OPERATION_TRANSACTION_MULTIPLE_OPERATIONS_NOT_SUPPORTED( // 用户错误：单CRUD操作事务不支持多个操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0242", // 错误代码
      "Multiple operations are not supported in single CRUD operation transactions", // 错误消息：单CRUD操作事务不支持多个操作
      "", // 错误原因
      ""), // 解决方案
  BATCH_RESULT_DOES_NOT_HAVE_GET_RESULT( // 用户错误：批结果没有get结果
      Category.USER_ERROR, // 错误分类：用户错误
      "0243", // 错误代码
      "This batch result doesn't have a get result", // 错误消息：此批结果没有get结果
      "", // 错误原因
      ""), // 解决方案
  BATCH_RESULT_DOES_NOT_HAVE_SCAN_RESULT( // 用户错误：批结果没有scan结果
      Category.USER_ERROR, // 错误分类：用户错误
      "0244", // 错误代码
      "This batch result doesn't have a scan result", // 错误消息：此批结果没有scan结果
      "", // 错误原因
      ""), // 解决方案
  JDBC_TIDB_UNSUPPORTED_COLUMN_TYPE_CONVERSION( // 用户错误：TiDB不支持此列类型转换
      Category.USER_ERROR, // 错误分类：用户错误
      "0245", // 错误代码
      "TiDB does not support column type conversion from %s to %s", // 错误消息：TiDB不支持从%s到%s的列类型转换
      "", // 错误原因
      ""), // 解决方案
  JDBC_ORACLE_INDEX_OR_KEY_ON_BLOB_COLUMN_NOT_SUPPORTED( // 用户错误：Oracle不支持在BLOB列上创建索引或键
      Category.USER_ERROR, // 错误分类：用户错误
      "0246", // 错误代码
      "With Oracle, using a BLOB column as partition key, clustering key or secondary index is not supported.", // 错误消息：在Oracle中，不支持将BLOB列用作分区键、聚类键或二级索引
      "", // 错误原因
      ""), // 解决方案
  JDBC_ORACLE_CROSS_PARTITION_SCAN_ORDERING_ON_BLOB_COLUMN_NOT_SUPPORTED( // 用户错误：Oracle不支持在跨分区扫描中对BLOB列设置排序
      Category.USER_ERROR, // 错误分类：用户错误
      "0247", // 错误代码
      "With Oracle, setting an ordering on a BLOB column when using a cross partition scan operation is not supported. Ordering: %s", // 错误消息：在Oracle中，使用跨分区扫描操作时不支持对BLOB列设置排序
      "", // 错误原因
      ""), // 解决方案
  JDBC_ORACLE_SELECTION_CONDITION_ON_BLOB_COLUMN_NOT_SUPPORTED( // 用户错误：Oracle不支持在选择操作中对BLOB列设置条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0248", // 错误代码
      "With Oracle, setting a condition on a BLOB column when using a selection operation is not supported. Condition: %s", // 错误消息：在Oracle中，使用选择操作时不支持对BLOB列设置条件
      "", // 错误原因
      ""), // 解决方案
  NAMESPACE_WITH_NON_SCALARDB_TABLES_CANNOT_BE_DROPPED( // 用户错误：包含非ScalarDB表的命名空间不能删除
      Category.USER_ERROR, // 错误分类：用户错误
      "0249", // 错误代码
      "The namespace has non-ScalarDB tables and cannot be dropped. Namespace: %s; Tables in the namespace: %s", // 错误消息：命名空间包含非ScalarDB表，不能删除
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_IMPORT_NOT_SUPPORTED( // 用户错误：对象存储不支持导入功能
      Category.USER_ERROR, // 错误分类：用户错误
      "0250", // 错误代码
      "Import-related functionality is not supported in Object Storage", // 错误消息：对象存储不支持导入相关功能
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_INDEX_NOT_SUPPORTED( // 用户错误：对象存储不支持索引功能
      Category.USER_ERROR, // 错误分类：用户错误
      "0251", // 错误代码
      "Index-related functionality is not supported in Object Storage", // 错误消息：对象存储不支持索引相关功能
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_DROP_COLUMN_NOT_SUPPORTED( // 用户错误：对象存储不支持删除列
      Category.USER_ERROR, // 错误分类：用户错误
      "0252", // 错误代码
      "Object Storage does not support the feature for dropping columns", // 错误消息：对象存储不支持删除列功能
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_RENAME_COLUMN_NOT_SUPPORTED( // 用户错误：对象存储不支持重命名列
      Category.USER_ERROR, // 错误分类：用户错误
      "0253", // 错误代码
      "Object Storage does not support the feature for renaming columns", // 错误消息：对象存储不支持重命名列功能
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_RENAME_TABLE_NOT_SUPPORTED( // 用户错误：对象存储不支持重命名表
      Category.USER_ERROR, // 错误分类：用户错误
      "0254", // 错误代码
      "Renaming tables is not supported in Object Storage", // 错误消息：对象存储不支持重命名表
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_ALTER_COLUMN_TYPE_NOT_SUPPORTED( // 用户错误：对象存储不支持修改列类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0255", // 错误代码
      "Object Storage does not support the feature for altering column types", // 错误消息：对象存储不支持修改列类型功能
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_CROSS_PARTITION_SCAN_WITH_ORDERING_NOT_SUPPORTED( // 用户错误：对象存储不支持带排序的跨分区扫描
      Category.USER_ERROR, // 错误分类：用户错误
      "0256", // 错误代码
      "Cross-partition scan with ordering is not supported in Object Storage", // 错误消息：对象存储不支持带排序的跨分区扫描
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_PRIMARY_KEY_CONTAINS_ILLEGAL_CHARACTER( // 用户错误：对象存储主键包含非法字符
      Category.USER_ERROR, // 错误分类：用户错误
      "0257", // 错误代码
      "The value of the column %s in the primary key contains an illegal character. Value: %s", // 错误消息：主键中列%s的值包含非法字符
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_SPECIFYING_TRANSACTION_METADATA_COLUMNS_IN_PROJECTION_NOT_ALLOWED( // 用户错误：共识提交不允许在投影中指定事务元数据列
      Category.USER_ERROR, // 错误分类：用户错误
      "0258", // 错误代码
      "Specifying transaction metadata columns in the projection is not allowed. Table: %s; Column: %s", // 错误消息：不允许在投影中指定事务元数据列
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_SPECIFYING_TRANSACTION_METADATA_COLUMNS_IN_ORDERING_NOT_ALLOWED( // 用户错误：共识提交不允许在排序中指定事务元数据列
      Category.USER_ERROR, // 错误分类：用户错误
      "0259", // 错误代码
      "Specifying transaction metadata columns in the ordering is not allowed. Table: %s; Column: %s", // 错误消息：不允许在排序中指定事务元数据列
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_INDEX_GET_NOT_ALLOWED_IN_SERIALIZABLE( // 用户错误：共识提交在可序列化隔离级别下不允许使用索引进行Get操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0260", // 错误代码
      "Get operations by using an index is not allowed in the SERIALIZABLE isolation level", // 错误消息：在SERIALIZABLE隔离级别下不允许使用索引进行Get操作
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_INDEX_SCAN_NOT_ALLOWED_IN_SERIALIZABLE( // 用户错误：共识提交在可序列化隔离级别下不允许使用索引进行Scan操作
      Category.USER_ERROR, // 错误分类：用户错误
      "0261", // 错误代码
      "Scan operations by using an index is not allowed in the SERIALIZABLE isolation level", // 错误消息：在SERIALIZABLE隔离级别下不允许使用索引进行Scan操作
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONDITION_ON_INDEXED_COLUMNS_NOT_ALLOWED_IN_CROSS_PARTITION_SCAN_IN_SERIALIZABLE( // 用户错误：共识提交在可序列化隔离级别下跨分区扫描中不允许对索引列设置条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0262", // 错误代码
      "Conditions on indexed columns in cross-partition scan operations are not allowed in the SERIALIZABLE isolation level", // 错误消息：在SERIALIZABLE隔离级别下，跨分区扫描操作中不允许对索引列设置条件
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_CLOUD_STORAGE_SERVICE_ACCOUNT_KEY_NOT_FOUND( // 用户错误：对象存储云存储服务账户密钥未找到
      Category.USER_ERROR, // 错误分类：用户错误
      "0263", // 错误代码
      "The service account key for Cloud Storage was not found.", // 错误消息：未找到云存储的服务账户密钥
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_CLOUD_STORAGE_SERVICE_ACCOUNT_KEY_LOAD_FAILED( // 用户错误：对象存储云存储服务账户密钥加载失败
      Category.USER_ERROR, // 错误分类：用户错误
      "0264", // 错误代码
      "Failed to load the service account key for Cloud Storage.", // 错误消息：加载云存储的服务账户密钥失败
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_NOT_SUPPORTED_IN_STORAGE( // 用户错误：存储不支持虚拟表
      Category.USER_ERROR, // 错误分类：用户错误
      "0265", // 错误代码
      "To support virtual tables, the atomicity unit of the storage must be at least at the namespace level. Storage: %s; Atomicity unit: %s", // 错误消息：要支持虚拟表，存储的原子性单元必须至少在命名空间级别
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_SOURCE_TABLES_OUTSIDE_OF_ATOMICITY_UNIT( // 用户错误：虚拟表源表在原子性单元之外
      Category.USER_ERROR, // 错误分类：用户错误
      "0266", // 错误代码
      "The source tables must reside within the atomicity unit of the storage. Storage: %s; Atomicity unit: %s; Left source table: %s; Right source table: %s", // 错误消息：源表必须位于存储的原子性单元内
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_VIRTUAL_TABLE_NOT_SUPPORTED( // 用户错误：DynamoDB不支持虚拟表功能
      Category.USER_ERROR, // 错误分类：用户错误
      "0267", // 错误代码
      "The virtual table functionality is not supported in DynamoDB", // 错误消息：DynamoDB不支持虚拟表功能
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_SOURCE_TABLES_HAVE_DIFFERENT_PRIMARY_KEY( // 用户错误：虚拟表源表具有不同的主键
      Category.USER_ERROR, // 错误分类：用户错误
      "0268", // 错误代码
      "The source tables must have the same primary key. Left source table: %s; Right source table: %s", // 错误消息：源表必须具有相同的主键
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_SOURCE_TABLES_HAVE_DIFFERENT_PRIMARY_KEY_TYPES( // 用户错误：虚拟表源表的主键列具有不同的数据类型
      Category.USER_ERROR, // 错误分类：用户错误
      "0269", // 错误代码
      "The source tables must have the same data types for primary key column. Column: %s; Left source table: %s; Right source table: %s", // 错误消息：源表的主键列必须具有相同的数据类型
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_SOURCE_TABLES_HAVE_DIFFERENT_CLUSTERING_ORDERS( // 用户错误：虚拟表源表的聚类键列具有不同的聚类顺序
      Category.USER_ERROR, // 错误分类：用户错误
      "0270", // 错误代码
      "The source tables must have the same clustering orders for clustering key column. Column: %s; Left source table: %s; Right source table: %s", // 错误消息：源表的聚类键列必须具有相同的聚类顺序
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_SOURCE_TABLES_HAVE_CONFLICTING_COLUMN_NAMES( // 用户错误：虚拟表源表有冲突的列名
      Category.USER_ERROR, // 错误分类：用户错误
      "0271", // 错误代码
      "The source tables have conflicting non-key column names. Left source table: %s; Right source table: %s; Conflicting columns: %s", // 错误消息：源表有冲突的非键列名
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_CANNOT_USE_VIRTUAL_TABLE_AS_SOURCE( // 用户错误：虚拟表不能用作源表
      Category.USER_ERROR, // 错误分类：用户错误
      "0272", // 错误代码
      "Virtual tables cannot be used as source tables. Source table: %s", // 错误消息：虚拟表不能用作源表
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_SOURCE_TABLES_IN_DIFFERENT_STORAGES( // 用户错误：虚拟表源表在不同的存储中
      Category.USER_ERROR, // 错误分类：用户错误
      "0273", // 错误代码
      "The source tables must be in the same storage. Left source table: %s; Right source table: %s", // 错误消息：源表必须在同一个存储中
      "", // 错误原因
      ""), // 解决方案
  VIRTUAL_TABLE_IN_DIFFERENT_STORAGE_FROM_SOURCE_TABLES( // 用户错误：虚拟表与源表在不同的存储中
      Category.USER_ERROR, // 错误分类：用户错误
      "0274", // 错误代码
      "The virtual table must be in the same storage as its source tables. Virtual table: %s; Left source table: %s; Right source table: %s", // 错误消息：虚拟表必须与其源表在同一个存储中
      "", // 错误原因
      ""), // 解决方案
  SOURCE_TABLES_CANNOT_BE_DROPPED_WHILE_VIRTUAL_TABLES_EXIST( // 用户错误：存在依赖虚拟表时不能删除源表
      Category.USER_ERROR, // 错误分类：用户错误
      "0275", // 错误代码
      "Source tables cannot be dropped while virtual tables depending on them exist. Source table: %s; Virtual tables: %s", // 错误消息：存在依赖它们的虚拟表时不能删除源表
      "", // 错误原因
      ""), // 解决方案
  DELETE_IF_IS_NULL_FOR_RIGHT_SOURCE_TABLE_NOT_ALLOWED_FOR_LEFT_OUTER_VIRTUAL_TABLES( // 用户错误：LEFT_OUTER虚拟表中不允许对右源表列使用DeleteIf IS_NULL条件
      Category.USER_ERROR, // 错误分类：用户错误
      "0276", // 错误代码
      "The DeleteIf IS_NULL condition for right source table columns is not allowed in LEFT_OUTER virtual tables. Virtual table: %s", // 错误消息：LEFT_OUTER虚拟表中不允许对右源表列使用DeleteIf IS_NULL条件
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_TRANSACTION_METADATA_DECOUPLING_NOT_SUPPORTED_STORAGE( // 用户错误：存储不支持共识提交事务元数据解耦功能
      Category.USER_ERROR, // 错误分类：用户错误
      "0277", // 错误代码
      "The transaction metadata decoupling feature is not supported in the storage. Storage %s", // 错误消息：存储不支持事务元数据解耦功能
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_TRANSACTION_METADATA_CONSISTENT_READS_NOT_GUARANTEED_STORAGE( // 用户错误：存储不能保证虚拟表的事务元数据一致性读取
      Category.USER_ERROR, // 错误分类：用户错误
      "0278", // 错误代码
      "The storage does not guarantee consistent reads for virtual tables. Depending on the storage configuration, " // 错误消息：存储不能保证虚拟表的一致性读取
          + "you may be able to adjust the settings to enable consistent reads. Please refer to the storage configuration for details. Storage: %s", // 根据存储配置，您可能能够调整设置以启用一致性读取，请参考存储配置了解详情
      "", // 错误原因
      ""), // 解决方案

  //
  // Errors for the concurrency error category
  //
  NO_MUTATION_APPLIED(Category.CONCURRENCY_ERROR, "0000", "No mutation was applied", "", ""), // 并发错误：未应用任何变更操作
  CASSANDRA_LOGGING_FAILED_IN_BATCH( // 并发错误：Cassandra批处理中日志记录失败
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0001", // 错误代码
      "Logging failed in the batch", // 错误消息：批处理中日志记录失败
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_OPERATION_FAILED_IN_BATCH( // 并发错误：Cassandra批处理中操作失败
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0002", // 错误代码
      "The operation failed in the batch with type %s", // 错误消息：批处理中类型为%s的操作失败
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_ERROR_OCCURRED_IN_BATCH( // 并发错误：Cassandra批处理中发生错误
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0003", // 错误代码
      "An error occurred in the batch. Details: %s", // 错误消息：批处理中发生错误
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_WRITE_TIMEOUT_IN_PAXOS_PHASE_IN_MUTATION( // 并发错误：Cassandra CAS操作中Paxos阶段写入超时
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0004", // 错误代码
      "A Paxos phase in the CAS operation failed", // 错误消息：CAS操作中的Paxos阶段失败
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_WRITE_TIMEOUT_IN_LEARN_PHASE_IN_MUTATION( // 并发错误：Cassandra CAS操作中学习阶段写入超时
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0005", // 错误代码
      "The learn phase in the CAS operation failed", // 错误消息：CAS操作中的学习阶段失败
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_WRITE_TIMEOUT_SIMPLE_WRITE_OPERATION_FAILED_IN_MUTATION( // 并发错误：Cassandra简单写入操作失败
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0006", // 错误代码
      "A simple write operation failed", // 错误消息：简单写入操作失败
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_ERROR_OCCURRED_IN_MUTATION( // 并发错误：Cassandra变更操作中发生错误
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0007", // 错误代码
      "An error occurred in the mutation. Details: %s", // 错误消息：变更操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  COSMOS_RETRY_WITH_ERROR_OCCURRED_IN_MUTATION( // 并发错误：Cosmos DB变更操作中发生RetryWith错误
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0008", // 错误代码
      "A RetryWith error occurred in the mutation. Details: %s", // 错误消息：变更操作中发生RetryWith错误
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_TRANSACTION_CONFLICT_OCCURRED_IN_MUTATION( // 并发错误：DynamoDB变更操作中发生事务冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0009", // 错误代码
      "A transaction conflict occurred in the mutation. Details: %s", // 错误消息：变更操作中发生事务冲突
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_CONFLICT_OCCURRED_IN_MUTATION( // 并发错误：JDBC变更操作中发生事务冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0010", // 错误代码
      "A transaction conflict occurred in the mutation. Details: %s", // 错误消息：变更操作中发生事务冲突
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_CONFLICT_OCCURRED( // 并发错误：JDBC事务冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0011", // 错误代码
      "A conflict occurred. Please try restarting the transaction. Details: %s", // 错误消息：发生冲突，请尝试重新启动事务
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_CONDITION_NOT_SATISFIED( // 并发错误：JDBC事务条件不满足
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0012", // 错误代码
      "The %s condition of the %s operation is not satisfied. Targeting column(s): %s", // 错误消息：%s操作的%s条件不满足
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_PREPARING_RECORD_EXISTS( // 并发错误：共识提交准备记录已存在
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0013", // 错误代码
      "The record being prepared already exists. Details: %s", // 错误消息：正在准备的记录已存在
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_PREPARING_RECORDS( // 并发错误：共识提交准备记录时发生冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0014", // 错误代码
      "A conflict occurred when preparing records. Details: %s", // 错误消息：准备记录时发生冲突
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_COMMITTING_STATE( // 并发错误：共识提交提交状态时发生冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0015", // 错误代码
      "The committing state in the coordinator failed. The transaction has been aborted. Details: %s", // 错误消息：协调器中的提交状态失败，事务已中止
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHILE_IMPLICIT_PRE_READ( // 并发错误：共识提交隐式预读取时发生冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0016", // 错误代码
      "A conflict occurred during implicit pre-read. Details: %s", // 错误消息：隐式预读取期间发生冲突
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_READ_UNCOMMITTED_RECORD( // 并发错误：共识提交读取未提交记录
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0017", // 错误代码
      "This record needs to be recovered. Table: %s; Partition Key: %s; Clustering Key: %s; Transaction ID that wrote the record: %s", // 错误消息：此记录需要恢复
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONDITION_NOT_SATISFIED_BECAUSE_RECORD_NOT_EXISTS( // 并发错误：共识提交条件不满足因为记录不存在
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0018", // 错误代码
      "The record does not exist, so the %s condition is not satisfied", // 错误消息：记录不存在，因此%s条件不满足
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONDITION_NOT_SATISFIED_BECAUSE_RECORD_EXISTS( // 并发错误：共识提交条件不满足因为记录存在
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0019", // 错误代码
      "The record exists, so the %s condition is not satisfied", // 错误消息：记录存在，因此%s条件不满足
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONDITION_NOT_SATISFIED( // 并发错误：共识提交条件不满足
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0020", // 错误代码
      "The condition on the column '%s' is not satisfied", // 错误消息：列'%s'上的条件不满足
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_ANTI_DEPENDENCY_FOUND( // 并发错误：共识提交发现反依赖
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0022", // 错误代码
      "An anti-dependency was found. The transaction has been aborted", // 错误消息：发现反依赖，事务已中止
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_CONFLICT_OCCURRED_IN_INSERT( // 并发错误：JDBC Insert操作中发生事务冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0023", // 错误代码
      "A transaction conflict occurred in the Insert operation", // 错误消息：Insert操作中发生事务冲突
      "", // 错误原因
      ""), // 解决方案
  SINGLE_CRUD_OPERATION_TRANSACTION_CONDITION_NOT_SATISFIED( // 并发错误：单CRUD操作事务条件不满足
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0024", // 错误代码
      "The %s condition of the %s operation is not satisfied. Targeting column(s): %s", // 错误消息：%s操作的%s条件不满足
      "", // 错误原因
      ""), // 解决方案
  SINGLE_CRUD_OPERATION_TRANSACTION_CONFLICT_OCCURRED_IN_INSERT( // 并发错误：单CRUD操作事务Insert操作中发生事务冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0025", // 错误代码
      "A transaction conflict occurred in the Insert operation", // 错误消息：Insert操作中发生事务冲突
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_COMMITTING_RECORDS( // 并发错误：共识提交提交记录时发生冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0026", // 错误代码
      "A conflict occurred when committing records. Details: %s", // 错误消息：提交记录时发生冲突
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_CONFLICT_OCCURRED_IN_MUTATION( // 并发错误：对象存储变更操作中发生冲突
      Category.CONCURRENCY_ERROR, // 错误分类：并发错误
      "0027", // 错误代码
      "A transaction conflict occurred in the mutation. Details: %s", // 错误消息：变更操作中发生事务冲突
      "", // 错误原因
      ""), // 解决方案

  //
  // Errors for the internal error category
  //
  CREATING_NAMESPACE_FAILED( // 内部错误：创建命名空间失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0000", // 错误代码
      "Creating the namespace failed. Namespace: %s", // 错误消息：创建命名空间失败
      "", // 错误原因
      ""), // 解决方案
  DROPPING_NAMESPACE_FAILED( // 内部错误：删除命名空间失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0001", // 错误代码
      "Dropping the namespace failed. Namespace: %s", // 错误消息：删除命名空间失败
      "", // 错误原因
      ""), // 解决方案
  CREATING_TABLE_FAILED( // 内部错误：创建表失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0002", // 错误代码
      "Creating the table failed. Table: %s", // 错误消息：创建表失败
      "", // 错误原因
      ""), // 解决方案
  DROPPING_TABLE_FAILED( // 内部错误：删除表失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0003", // 错误代码
      "Dropping the table failed. Table: %s", // 错误消息：删除表失败
      "", // 错误原因
      ""), // 解决方案
  TRUNCATING_TABLE_FAILED( // 内部错误：截断表失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0004", // 错误代码
      "Truncating the table failed. Table: %s", // 错误消息：截断表失败
      "", // 错误原因
      ""), // 解决方案
  CREATING_INDEX_FAILED( // 内部错误：创建索引失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0005", // 错误代码
      "Creating the index failed. Table: %s, Column: %s", // 错误消息：创建索引失败
      "", // 错误原因
      ""), // 解决方案
  DROPPING_INDEX_FAILED( // 内部错误：删除索引失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0006", // 错误代码
      "Dropping the index failed. Table: %s, Column: %s", // 错误消息：删除索引失败
      "", // 错误原因
      ""), // 解决方案
  GETTING_TABLE_METADATA_FAILED( // 内部错误：获取表元数据失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0007", // 错误代码
      "Getting the table metadata failed. Table: %s", // 错误消息：获取表元数据失败
      "", // 错误原因
      ""), // 解决方案
  GETTING_TABLE_NAMES_IN_NAMESPACE_FAILED( // 内部错误：获取命名空间中的表名失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0008", // 错误代码
      "Getting the table names in the namespace failed. Namespace: %s", // 错误消息：获取命名空间中的表名失败
      "", // 错误原因
      ""), // 解决方案
  CHECKING_NAMESPACE_EXISTENCE_FAILED( // 内部错误：检查命名空间存在性失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0009", // 错误代码
      "Checking the namespace existence failed. Namespace: %s", // 错误消息：检查命名空间存在性失败
      "", // 错误原因
      ""), // 解决方案
  CHECKING_TABLE_EXISTENCE_FAILED( // 内部错误：检查表存在性失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0010", // 错误代码
      "Checking the table existence failed. Table: %s", // 错误消息：检查表存在性失败
      "", // 错误原因
      ""), // 解决方案
  CHECKING_INDEX_EXISTENCE_FAILED( // 内部错误：检查索引存在性失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0011", // 错误代码
      "Checking the index existence failed. Table: %s; Column: %s", // 错误消息：检查索引存在性失败
      "", // 错误原因
      ""), // 解决方案
  REPAIRING_NAMESPACE_FAILED( // 内部错误：修复命名空间失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0012", // 错误代码
      "Repairing the namespace failed. Namespace: %s", // 错误消息：修复命名空间失败
      "", // 错误原因
      ""), // 解决方案
  REPAIRING_TABLE_FAILED( // 内部错误：修复表失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0013", // 错误代码
      "Repairing the table failed. Table: %s", // 错误消息：修复表失败
      "", // 错误原因
      ""), // 解决方案
  ADDING_NEW_COLUMN_TO_TABLE_FAILED( // 内部错误：向表添加新列失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0014", // 错误代码
      "Adding a new column to the table failed. Table: %s; Column: %s; ColumnType: %s", // 错误消息：向表添加新列失败
      "", // 错误原因
      ""), // 解决方案
  GETTING_NAMESPACE_NAMES_FAILED( // 内部错误：获取命名空间名称失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0015", // 错误代码
      "Getting the namespace names failed", // 错误消息：获取命名空间名称失败
      "", // 错误原因
      ""), // 解决方案
  GETTING_IMPORT_TABLE_METADATA_FAILED( // 内部错误：获取导入表的元数据失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0016", // 错误代码
      "Getting the table metadata of the table being imported failed. Table: %s", // 错误消息：获取正在导入的表的元数据失败
      "", // 错误原因
      ""), // 解决方案
  IMPORTING_TABLE_FAILED( // 内部错误：导入表失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0017", // 错误代码
      "Importing the table failed. Table: %s", // 错误消息：导入表失败
      "", // 错误原因
      ""), // 解决方案
  ADDING_RAW_COLUMN_TO_TABLE_FAILED( // 内部错误：向表添加原始列失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0018", // 错误代码
      "Adding the raw column to the table failed. Table: %s; Column: %s; ColumnType: %s", // 错误消息：向表添加原始列失败
      "", // 错误原因
      ""), // 解决方案
  UPGRADING_SCALAR_DB_ENV_FAILED( // 内部错误：升级ScalarDB环境失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0019", // 错误代码
      "Upgrading the ScalarDB environment failed", // 错误消息：升级ScalarDB环境失败
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_WRITE_TIMEOUT_WITH_OTHER_WRITE_TYPE_IN_MUTATION( // 内部错误：Cassandra变更操作中WriteType既不是CAS也不是SIMPLE
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0020", // 错误代码
      "Something wrong because WriteType is neither CAS nor SIMPLE", // 错误消息：有问题，因为WriteType既不是CAS也不是SIMPLE
      "", // 错误原因
      ""), // 解决方案
  CASSANDRA_ERROR_OCCURRED_IN_SELECTION( // 内部错误：Cassandra选择操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0021", // 错误代码
      "An error occurred in the selection. Details: %s", // 错误消息：选择操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  COSMOS_ERROR_OCCURRED_IN_MUTATION( // 内部错误：Cosmos DB变更操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0022", // 错误代码
      "An error occurred in the mutation. Details: %s", // 错误消息：变更操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  COSMOS_ERROR_OCCURRED_IN_SELECTION( // 内部错误：Cosmos DB选择操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0023", // 错误代码
      "An error occurred in the selection. Details: %s", // 错误消息：选择操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_ERROR_OCCURRED_IN_MUTATION( // 内部错误：DynamoDB变更操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0024", // 错误代码
      "An error occurred in the mutation. Details: %s", // 错误消息：变更操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  DYNAMO_ERROR_OCCURRED_IN_SELECTION( // 内部错误：DynamoDB选择操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0025", // 错误代码
      "An error occurred in the selection. Details: %s", // 错误消息：选择操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  JDBC_ERROR_OCCURRED_IN_MUTATION( // 内部错误：JDBC变更操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0026", // 错误代码
      "An error occurred in the mutation. Details: %s", // 错误消息：变更操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  JDBC_ERROR_OCCURRED_IN_SELECTION( // 内部错误：JDBC选择操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0027", // 错误代码
      "An error occurred in the selection. Details: %s", // 错误消息：选择操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  JDBC_FETCHING_NEXT_RESULT_FAILED( // 内部错误：JDBC获取下一个结果失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0028", // 错误代码
      "Fetching the next result failed. Details: %s", // 错误消息：获取下一个结果失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_ROLLING_BACK_TRANSACTION_FAILED( // 内部错误：JDBC事务回滚失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0029", // 错误代码
      "Rolling back the transaction failed. Details: %s", // 错误消息：回滚事务失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_COMMITTING_TRANSACTION_FAILED( // 内部错误：JDBC事务提交失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0030", // 错误代码
      "Committing the transaction failed. Details: %s", // 错误消息：提交事务失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_GET_OPERATION_FAILED( // 内部错误：JDBC事务Get操作失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0031", // 错误代码
      "The Get operation failed. Details: %s", // 错误消息：Get操作失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_SCAN_OPERATION_FAILED( // 内部错误：JDBC事务Scan操作失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0032", // 错误代码
      "The Scan operation failed. Details: %s", // 错误消息：Scan操作失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_PUT_OPERATION_FAILED( // 内部错误：JDBC事务Put操作失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0033", // 错误代码
      "The Put operation failed. Details: %s", // 错误消息：Put操作失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_DELETE_OPERATION_FAILED( // 内部错误：JDBC事务Delete操作失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0034", // 错误代码
      "The Delete operation failed. Details: %s", // 错误消息：Delete操作失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_BEGINNING_TRANSACTION_FAILED( // 内部错误：JDBC事务开始事务失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0035", // 错误代码
      "Beginning a transaction failed. Details: %s", // 错误消息：开始事务失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_PREPARING_RECORDS_FAILED( // 内部错误：共识提交准备记录失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0036", // 错误代码
      "Preparing records failed. Details: %s", // 错误消息：准备记录失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_VALIDATION_FAILED( // 内部错误：共识提交验证失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0037", // 错误代码
      "Validation failed. Details: %s", // 错误消息：验证失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_EXECUTING_IMPLICIT_PRE_READ_FAILED( // 内部错误：共识提交执行隐式预读取失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0038", // 错误代码
      "Executing implicit pre-read failed. Details: %s", // 错误消息：执行隐式预读取失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_READING_RECORD_FROM_STORAGE_FAILED( // 内部错误：共识提交从底层存储读取记录失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0039", // 错误代码
      "Reading a record from the underlying storage failed. Details: %s", // 错误消息：从底层存储读取记录失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_SCANNING_RECORDS_FROM_STORAGE_FAILED( // 内部错误：共识提交从底层存储扫描记录失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0040", // 错误代码
      "Scanning records from the underlying storage failed. Details: %s", // 错误消息：从底层存储扫描记录失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_ROLLBACK_FAILED_BECAUSE_TRANSACTION_ALREADY_COMMITTED( // 内部错误：共识提交回滚失败因为事务已提交
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0041", // 错误代码
      "Rollback failed because the transaction has already been committed", // 错误消息：回滚失败因为事务已提交
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_ROLLBACK_FAILED(Category.INTERNAL_ERROR, "0042", "Rollback failed", "", ""), // 内部错误：共识提交回滚失败
  JDBC_TRANSACTION_INSERT_OPERATION_FAILED( // 内部错误：JDBC事务Insert操作失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0043", // 错误代码
      "The Insert operation failed. Details: %s", // 错误消息：Insert操作失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_UPSERT_OPERATION_FAILED( // 内部错误：JDBC事务Upsert操作失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0044", // 错误代码
      "The Upsert operation failed. Details: %s", // 错误消息：Upsert操作失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_UPDATE_OPERATION_FAILED( // 内部错误：JDBC事务Update操作失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0045", // 错误代码
      "The Update operation failed. Details: %s", // 错误消息：Update操作失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_HANDLING_BEFORE_PREPARATION_HOOK_FAILED( // 内部错误：共识提交处理准备前钩子失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0046", // 错误代码
      "Handling the before-preparation hook failed. Details: %s", // 错误消息：处理准备前钩子失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_TRANSACTION_GETTING_SCANNER_FAILED( // 内部错误：JDBC事务获取扫描器失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0054", // 错误代码
      "Getting the scanner failed. Details: %s", // 错误消息：获取扫描器失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_CLOSING_SCANNER_FAILED( // 内部错误：JDBC关闭扫描器失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0055", // 错误代码
      "Closing the scanner failed. Details: %s", // 错误消息：关闭扫描器失败
      "", // 错误原因
      ""), // 解决方案
  GETTING_STORAGE_INFO_FAILED( // 内部错误：获取存储信息失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0056", // 错误代码
      "Getting the storage information failed. Namespace: %s", // 错误消息：获取存储信息失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_RECOVERING_RECORDS_FAILED( // 内部错误：共识提交恢复记录失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0057", // 错误代码
      "Recovering records failed. Details: %s", // 错误消息：恢复记录失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_COMMITTING_RECORDS_FAILED( // 内部错误：共识提交提交记录失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0058", // 错误代码
      "Committing records failed. Details: %s", // 错误消息：提交记录失败
      "", // 错误原因
      ""), // 解决方案
  DROPPING_COLUMN_FROM_TABLE_FAILED( // 内部错误：从表删除列失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0059", // 错误代码
      "Dropping a column from the table failed. Table: %s; Column: %s", // 错误消息：从表删除列失败
      "", // 错误原因
      ""), // 解决方案
  RENAMING_COLUMN_FAILED( // 内部错误：重命名列失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0060", // 错误代码
      "Renaming a column failed. Table: %s; Old column name: %s; New column name: %s", // 错误消息：重命名列失败
      "", // 错误原因
      ""), // 解决方案
  RENAMING_TABLE_FAILED( // 内部错误：重命名表失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0061", // 错误代码
      "Renaming a table failed. Old table name: %s; New table name: %s", // 错误消息：重命名表失败
      "", // 错误原因
      ""), // 解决方案
  ALTERING_COLUMN_TYPE_FAILED( // 内部错误：修改列类型失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0062", // 错误代码
      "Altering a column type failed. Table: %s; Column: %s; New column type: %s", // 错误消息：修改列类型失败
      "", // 错误原因
      ""), // 解决方案
  JDBC_MYSQL_GETTING_CONNECTION_METADATA_FAILED( // 内部错误：获取MySQL JDBC连接元数据失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0063", // 错误代码
      "Getting the MySQL JDBC connection metadata failed. Details: %s", // 错误消息：获取MySQL JDBC连接元数据失败
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_ERROR_OCCURRED_IN_SELECTION( // 内部错误：对象存储选择操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0064", // 错误代码
      "An error occurred in the selection. Details: %s", // 错误消息：选择操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  OBJECT_STORAGE_ERROR_OCCURRED_IN_MUTATION( // 内部错误：对象存储变更操作中发生错误
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0065", // 错误代码
      "An error occurred in the mutation. Details: %s", // 错误消息：变更操作中发生错误
      "", // 错误原因
      ""), // 解决方案
  CREATING_VIRTUAL_TABLE_FAILED( // 内部错误：创建虚拟表失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0066", // 错误代码
      "Creating the virtual table failed. Virtual table: %s; Left source table: %s; Right source table: %s", // 错误消息：创建虚拟表失败
      "", // 错误原因
      ""), // 解决方案
  GETTING_VIRTUAL_TABLE_INFO_FAILED( // 内部错误：获取虚拟表信息失败
      Category.INTERNAL_ERROR, // 错误分类：内部错误
      "0067", // 错误代码
      "Getting the virtual table information failed. Table: %s", // 错误消息：获取虚拟表信息失败
      "", // 错误原因
      ""), // 解决方案

  //
  // Errors for the unknown transaction status error category
  //
  JDBC_TRANSACTION_UNKNOWN_TRANSACTION_STATUS( // 未知事务状态错误：JDBC事务状态未知
      Category.UNKNOWN_TRANSACTION_STATUS_ERROR, // 错误分类：未知事务状态错误
      "0000", // 错误代码
      "Rolling back the transaction failed. Details: %s", // 错误消息：回滚事务失败
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_COMMITTING_STATE_FAILED_WITH_NO_MUTATION_EXCEPTION_BUT_COORDINATOR_STATUS_DOES_NOT_EXIST( // 未知事务状态错误：共识提交提交状态失败但协调器状态不存在
      Category.UNKNOWN_TRANSACTION_STATUS_ERROR, // 错误分类：未知事务状态错误
      "0001", // 错误代码
      "Committing state failed with NoMutationException, but the coordinator status does not exist. Details: %s", // 错误消息：提交状态失败但协调器状态不存在
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_CANNOT_GET_COORDINATOR_STATUS( // 未知事务状态错误：共识提交无法获取协调器状态
      Category.UNKNOWN_TRANSACTION_STATUS_ERROR, // 错误分类：未知事务状态错误
      "0002", // 错误代码
      "The coordinator status cannot be retrieved. Details: %s", // 错误消息：无法检索协调器状态
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_UNKNOWN_COORDINATOR_STATUS( // 未知事务状态错误：共识提交协调器状态未知
      Category.UNKNOWN_TRANSACTION_STATUS_ERROR, // 错误分类：未知事务状态错误
      "0003", // 错误代码
      "The coordinator status is unknown. Details: %s", // 错误消息：协调器状态未知
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_ABORTING_STATE_FAILED_WITH_NO_MUTATION_EXCEPTION_BUT_COORDINATOR_STATUS_DOES_NOT_EXIST( // 未知事务状态错误：共识提交中止状态失败但协调器状态不存在
      Category.UNKNOWN_TRANSACTION_STATUS_ERROR, // 错误分类：未知事务状态错误
      "0004", // 错误代码
      "Aborting state failed with NoMutationException, but the coordinator status does not exist. Details: %s", // 错误消息：中止状态失败但协调器状态不存在
      "", // 错误原因
      ""), // 解决方案
  CONSENSUS_COMMIT_ONE_PHASE_COMMITTING_RECORDS_FAILED( // 未知事务状态错误：共识提交一阶段提交记录失败
      Category.UNKNOWN_TRANSACTION_STATUS_ERROR, // 错误分类：未知事务状态错误
      "0005", // 错误代码
      "One-phase committing records failed. Details: %s", // 错误消息：一阶段提交记录失败
      "", // 错误原因
      ""), // 解决方案
  ;

  private static final String COMPONENT_NAME = "DB-CORE"; // 组件名称常量，标识此错误属于DB-CORE组件

  private final Category category; // 错误分类，表示错误属于哪个类别（用户错误、并发错误、内部错误或未知事务状态错误）
  private final String id; // 错误ID，用于唯一标识每个错误类型
  private final String message; // 错误消息，描述错误的具体内容
  private final String cause; // 错误原因，解释错误发生的原因
  private final String solution; // 解决方案，提供解决错误的建议

  CoreError(Category category, String id, String message, String cause, String solution) { // 构造函数，初始化错误枚举实例
    validate(COMPONENT_NAME, category, id, message, cause, solution); // 验证错误参数的有效性

    this.category = category; // 设置错误分类
    this.id = id; // 设置错误ID
    this.message = message; // 设置错误消息
    this.cause = cause; // 设置错误原因
    this.solution = solution; // 设置解决方案
  }

  @Override
  public String getComponentName() { // 获取组件名称的方法，实现ScalarDbError接口
    return COMPONENT_NAME; // 返回组件名称常量
  }

  @Override
  public Category getCategory() { // 获取错误分类的方法，实现ScalarDbError接口
    return category; // 返回错误分类字段
  }

  @Override
  public String getId() { // 获取错误ID的方法，实现ScalarDbError接口
    return id; // 返回错误ID字段
  }

  @Override
  public String getMessage() { // 获取错误消息的方法，实现ScalarDbError接口
    return message; // 返回错误消息字段
  }

  @Override
  public String getCause() { // 获取错误原因的方法，实现ScalarDbError接口
    return cause; // 返回错误原因字段
  }

  @Override
  public String getSolution() { // 获取解决方案的方法，实现ScalarDbError接口
    return solution; // 返回解决方案字段
  }
}