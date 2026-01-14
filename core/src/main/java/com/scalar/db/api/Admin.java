package com.scalar.db.api; // 定义Admin接口所在的包路径，属于ScalarDB的API层

import com.scalar.db.common.CoreError; // 导入核心错误类，用于构建错误消息
import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常类，所有管理操作失败时抛出此异常
import com.scalar.db.io.DataType; // 导入数据类型类，用于定义列的数据类型
import com.scalar.db.util.ScalarDbUtils; // 导入ScalarDB工具类，提供通用工具方法
import java.util.Collections; // 导入集合工具类，用于创建不可修改的空集合
import java.util.Map; // 导入Map接口，用于传递选项参数
import java.util.Set; // 导入Set接口，用于返回命名空间和表名集合
import javax.annotation.Nullable; // 导入可空注解，标记可能返回null的方法

/** An administrative interface. */ // 英文文档注释：这是一个管理接口
public interface Admin { // 定义Admin接口，提供ScalarDB数据库的管理功能，包括命名空间、表、索引的创建、删除、修改等操作

  /**
   * Creates a namespace.
   * // 英文文档注释：创建一个命名空间
   *
   * @param namespace the namespace to create
   * // 参数说明：要创建的命名空间名称
   * @param options namespace creation options
   * // 参数说明：创建命名空间的选项配置
   * @throws IllegalArgumentException if the namespace already exists
   * // 异常说明：如果命名空间已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void createNamespace(String namespace, Map<String, String> options) throws ExecutionException; // 核心方法：创建命名空间，由具体存储实现类提供具体逻辑

  /**
   * Creates a namespace.
   * // 英文文档注释：创建一个命名空间（带ifNotExists参数的便捷方法）
   *
   * @param namespace the namespace to create
   * // 参数说明：要创建的命名空间名称
   * @param ifNotExists if set to true, the namespace will be created only if it does not exist
   *     already. If set to false, it will throw an exception if it already exists
   * // 参数说明：如果为true，仅在命名空间不存在时创建；如果为false，命名空间已存在时抛出异常
   * @param options namespace creation options
   * // 参数说明：创建命名空间的选项配置
   * @throws IllegalArgumentException if the namespace already exists if ifNotExists is set to false
   * // 异常说明：如果ifNotExists为false且命名空间已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createNamespace(String namespace, boolean ifNotExists, Map<String, String> options) // 默认方法：带ifNotExists参数的创建命名空间方法，提供幂等性支持
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    if (ifNotExists && namespaceExists(namespace)) { // 如果设置了ifNotExists且命名空间已存在
      return; // 直接返回，不执行创建操作，实现幂等性
    }
    createNamespace(namespace, options); // 调用核心创建方法执行实际创建操作
  }

  /**
   * Creates a namespace.
   * // 英文文档注释：创建一个命名空间（带ifNotExists参数的便捷方法，无options）
   *
   * @param namespace the namespace to create
   * // 参数说明：要创建的命名空间名称
   * @param ifNotExists if set to true, the namespace will be created only if it does not exist
   *     already. If set to false, it will throw an exception if it already exists
   * // 参数说明：如果为true，仅在命名空间不存在时创建；如果为false，命名空间已存在时抛出异常
   * @throws IllegalArgumentException if the namespace already exists if ifNotExists is set to false
   * // 异常说明：如果ifNotExists为false且命名空间已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createNamespace(String namespace, boolean ifNotExists) throws ExecutionException { // 默认方法：带ifNotExists参数但不带options的创建命名空间方法
    createNamespace(namespace, ifNotExists, Collections.emptyMap()); // 调用带options的重载方法，传入空的options集合
  }

  /**
   * Creates a namespace.
   * // 英文文档注释：创建一个命名空间（最简化的便捷方法）
   *
   * @param namespace the namespace to create
   * // 参数说明：要创建的命名空间名称
   * @throws IllegalArgumentException if the namespace already exists
   * // 异常说明：如果命名空间已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createNamespace(String namespace) throws ExecutionException { // 默认方法：最简化的创建命名空间方法，只有namespace参数
    createNamespace(namespace, Collections.emptyMap()); // 调用核心创建方法，传入空的options集合
  }

  /**
   * Creates a new table.
   * // 英文文档注释：创建一个新表
   *
   * @param namespace a namespace already created
   * // 参数说明：已存在的命名空间名称
   * @param table a table to create
   * // 参数说明：要创建的表名
   * @param metadata a metadata to create
   * // 参数说明：表的元数据，包含列定义、分区键、聚类键等信息
   * @param options options to create
   * // 参数说明：创建表的选项配置
   * @throws IllegalArgumentException if the namespace does not exist or the table already exists
   * // 异常说明：如果命名空间不存在或表已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void createTable( // 核心方法：创建表，由具体存储实现类提供具体逻辑
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 方法参数：命名空间、表名、表元数据、选项配置
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Creates a new table.
   * // 英文文档注释：创建一个新表（带ifNotExists参数的便捷方法）
   *
   * @param namespace an existing namespace
   * // 参数说明：已存在的命名空间名称
   * @param table a table to create
   * // 参数说明：要创建的表名
   * @param metadata a metadata to create
   * // 参数说明：表的元数据，包含列定义、分区键、聚类键等信息
   * @param ifNotExists if set to true, the table will be created only if it does not exist already.
   *     If set to false, it will throw an exception if it already exists
   * // 参数说明：如果为true，仅在表不存在时创建；如果为false，表已存在时抛出异常
   * @param options options to create
   * // 参数说明：创建表的选项配置
   * @throws IllegalArgumentException if the namespace does not exist. Or if the table already
   *     exists if ifNotExists is set to false
   * // 异常说明：如果命名空间不存在，或ifNotExists为false且表已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createTable( // 默认方法：带ifNotExists参数的创建表方法，提供幂等性支持
      String namespace, // 参数：命名空间名称
      String table, // 参数：表名
      TableMetadata metadata, // 参数：表元数据
      boolean ifNotExists, // 参数：是否仅在表不存在时创建
      Map<String, String> options) // 参数：选项配置
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    if (ifNotExists && tableExists(namespace, table)) { // 如果设置了ifNotExists且表已存在
      return; // 直接返回，不执行创建操作，实现幂等性
    }
    createTable(namespace, table, metadata, options); // 调用核心创建方法执行实际创建操作
  }

  /**
   * Creates a new table.
   * // 英文文档注释：创建一个新表（带ifNotExists参数但无options的便捷方法）
   *
   * @param namespace an existing namespace
   * // 参数说明：已存在的命名空间名称
   * @param table a table to create
   * // 参数说明：要创建的表名
   * @param metadata a metadata to create
   * // 参数说明：表的元数据，包含列定义、分区键、聚类键等信息
   * @param ifNotExists if set to true, the table will be created only if it does not exist already.
   *     If set to false, it will throw an exception if it already exists
   * // 参数说明：如果为true，仅在表不存在时创建；如果为false，表已存在时抛出异常
   * @throws IllegalArgumentException if the namespace does not exist. Or if the table already
   *     exists if ifNotExists is set to false
   * // 异常说明：如果命名空间不存在，或ifNotExists为false且表已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createTable( // 默认方法：带ifNotExists参数但不带options的创建表方法
      String namespace, String table, TableMetadata metadata, boolean ifNotExists) // 方法参数：命名空间、表名、表元数据、ifNotExists标志
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    createTable(namespace, table, metadata, ifNotExists, Collections.emptyMap()); // 调用带options的重载方法，传入空的options集合
  }

  /**
   * Creates a new table.
   * // 英文文档注释：创建一个新表（不带ifNotExists和options的便捷方法）
   *
   * @param namespace an existing namespace
   * // 参数说明：已存在的命名空间名称
   * @param table a table to create
   * // 参数说明：要创建的表名
   * @param metadata a metadata to create
   * // 参数说明：表的元数据，包含列定义、分区键、聚类键等信息
   * @throws IllegalArgumentException if the namespace does not exist or the table already exists
   * // 异常说明：如果命名空间不存在或表已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createTable(String namespace, String table, TableMetadata metadata) // 默认方法：最简化的创建表方法，只有namespace、table、metadata参数
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    createTable(namespace, table, metadata, Collections.emptyMap()); // 调用核心创建方法，传入空的options集合
  }

  /**
   * Drops the specified table.
   * // 英文文档注释：删除指定的表
   *
   * @param namespace a namespace to drop
   * // 参数说明：要删除的表所在的命名空间
   * @param table a table to drop
   * // 参数说明：要删除的表名
   * @throws IllegalArgumentException if the table does not exist
   * // 异常说明：如果表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void dropTable(String namespace, String table) throws ExecutionException; // 核心方法：删除表，由具体存储实现类提供具体逻辑

  /**
   * Drops the specified table.
   * // 英文文档注释：删除指定的表（带ifExists参数的便捷方法）
   *
   * @param namespace a namespace to drop
   * // 参数说明：要删除的表所在的命名空间
   * @param table a table to drop
   * // 参数说明：要删除的表名
   * @param ifExists if set to true, the table will be dropped only if it exists. If set to false,
   *     it will throw an exception if it does not exist
   * // 参数说明：如果为true，仅在表存在时删除；如果为false，表不存在时抛出异常
   * @throws IllegalArgumentException if the table does not exist if ifExists is set to false
   * // 异常说明：如果ifExists为false且表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void dropTable(String namespace, String table, boolean ifExists) // 默认方法：带ifExists参数的删除表方法，提供幂等性支持
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    if (ifExists && !tableExists(namespace, table)) { // 如果设置了ifExists且表不存在
      return; // 直接返回，不执行删除操作，实现幂等性
    }
    dropTable(namespace, table); // 调用核心删除方法执行实际删除操作
  }

  /**
   * Drops the specified namespace.
   * // 英文文档注释：删除指定的命名空间
   *
   * @param namespace a namespace to drop
   * // 参数说明：要删除的命名空间名称
   * @throws IllegalArgumentException if the namespace does not exist or the namespace is not empty
   * // 异常说明：如果命名空间不存在或命名空间不为空则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void dropNamespace(String namespace) throws ExecutionException; // 核心方法：删除命名空间，由具体存储实现类提供具体逻辑

  /**
   * Drops the specified namespace.
   * // 英文文档注释：删除指定的命名空间（带ifExists参数的便捷方法）
   *
   * @param namespace a namespace to drop
   * // 参数说明：要删除的命名空间名称
   * @param ifExists if set to true, the namespace will be dropped only if it exists. If set to
   *     false, it will throw an exception if it does not exist
   * // 参数说明：如果为true，仅在命名空间存在时删除；如果为false，命名空间不存在时抛出异常
   * @throws IllegalArgumentException if the namespace does not exist if ifExists is set to false.
   *     Or if the namespace is not empty
   * // 异常说明：如果ifExists为false且命名空间不存在，或命名空间不为空则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void dropNamespace(String namespace, boolean ifExists) throws ExecutionException { // 默认方法：带ifExists参数的删除命名空间方法，提供幂等性支持
    if (ifExists && !namespaceExists(namespace)) { // 如果设置了ifExists且命名空间不存在
      return; // 直接返回，不执行删除操作，实现幂等性
    }
    dropNamespace(namespace); // 调用核心删除方法执行实际删除操作
  }

  /**
   * Truncates the specified table.
   * // 英文文档注释：清空指定的表（删除表中所有数据但保留表结构）
   *
   * @param namespace a namespace to truncate
   * // 参数说明：要清空的表所在的命名空间
   * @param table a table to truncate
   * // 参数说明：要清空的表名
   * @throws IllegalArgumentException if the table does not exist
   * // 异常说明：如果表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void truncateTable(String namespace, String table) throws ExecutionException; // 核心方法：清空表，删除表中所有数据但保留表结构

  /**
   * Creates a secondary index for the specified column of the specified table.
   * // 英文文档注释：为指定表的指定列创建二级索引
   *
   * @param namespace a namespace to create a secondary index
   * // 参数说明：要创建二级索引的表所在的命名空间
   * @param table a table to create a secondary index
   * // 参数说明：要创建二级索引的表名
   * @param columnName a name of the target column
   * // 参数说明：要创建索引的目标列名
   * @param options options to create a secondary index
   * // 参数说明：创建二级索引的选项配置
   * @throws IllegalArgumentException if the table does not exist or the column does not exist or
   *     the index already exists
   * // 异常说明：如果表不存在、列不存在或索引已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void createIndex(String namespace, String table, String columnName, Map<String, String> options) // 核心方法：创建二级索引，由具体存储实现类提供具体逻辑
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Creates a secondary index for the specified column of the specified table.
   * // 英文文档注释：为指定表的指定列创建二级索引（带ifNotExists参数的便捷方法）
   *
   * @param namespace a namespace to create a secondary index
   * // 参数说明：要创建二级索引的表所在的命名空间
   * @param table a table to create a secondary index
   * // 参数说明：要创建二级索引的表名
   * @param columnName a name of the target column
   * // 参数说明：要创建索引的目标列名
   * @param ifNotExists if set to true, the secondary index will be created only if it does not
   *     exist already. If set to false, it will throw an exception if it already exists
   * // 参数说明：如果为true，仅在索引不存在时创建；如果为false，索引已存在时抛出异常
   * @param options options to create a secondary index
   * // 参数说明：创建二级索引的选项配置
   * @throws IllegalArgumentException if the table does not exist or the column does not exist. Or
   *     the index already exists if ifNotExists is set to false
   * // 异常说明：如果表不存在、列不存在，或ifNotExists为false且索引已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createIndex( // 默认方法：带ifNotExists参数的创建二级索引方法，提供幂等性支持
      String namespace, // 参数：命名空间名称
      String table, // 参数：表名
      String columnName, // 参数：列名
      boolean ifNotExists, // 参数：是否仅在索引不存在时创建
      Map<String, String> options) // 参数：选项配置
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    if (ifNotExists && indexExists(namespace, table, columnName)) { // 如果设置了ifNotExists且索引已存在
      return; // 直接返回，不执行创建操作，实现幂等性
    }
    createIndex(namespace, table, columnName, options); // 调用核心创建方法执行实际创建操作
  }

  /**
   * Creates a secondary index for the specified column of the specified table.
   * // 英文文档注释：为指定表的指定列创建二级索引（带ifNotExists参数但无options的便捷方法）
   *
   * @param namespace a namespace to create a secondary index
   * // 参数说明：要创建二级索引的表所在的命名空间
   * @param table a table to create a secondary index
   * // 参数说明：要创建二级索引的表名
   * @param columnName a name of the target column
   * // 参数说明：要创建索引的目标列名
   * @param ifNotExists if set to true, the secondary index will be created only if it does not
   *     exist already. If set to false, it will throw an exception if it already exists
   * // 参数说明：如果为true，仅在索引不存在时创建；如果为false，索引已存在时抛出异常
   * @throws IllegalArgumentException if the table does not exist or the column does not exist. Or
   *     the index already exists if ifNotExists is set to false
   * // 异常说明：如果表不存在、列不存在，或ifNotExists为false且索引已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createIndex(String namespace, String table, String columnName, boolean ifNotExists) // 默认方法：带ifNotExists参数但不带options的创建二级索引方法
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    createIndex(namespace, table, columnName, ifNotExists, Collections.emptyMap()); // 调用带options的重载方法，传入空的options集合
  }

  /**
   * Creates a secondary index for the specified column of the specified table.
   * // 英文文档注释：为指定表的指定列创建二级索引（最简化的便捷方法）
   *
   * @param namespace a namespace to create a secondary index
   * // 参数说明：要创建二级索引的表所在的命名空间
   * @param table a table to create a secondary index
   * // 参数说明：要创建二级索引的表名
   * @param columnName a name of the target column
   * // 参数说明：要创建索引的目标列名
   * @throws IllegalArgumentException if the table does not exist or the column does not exist or
   *     the index already exists
   * // 异常说明：如果表不存在、列不存在或索引已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void createIndex(String namespace, String table, String columnName) // 默认方法：最简化的创建二级索引方法，只有namespace、table、columnName参数
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    createIndex(namespace, table, columnName, Collections.emptyMap()); // 调用核心创建方法，传入空的options集合
  }

  /**
   * Drops a secondary index for the specified column of the specified table.
   * // 英文文档注释：删除指定表的指定列的二级索引
   *
   * @param namespace a namespace to drop a secondary index
   * // 参数说明：要删除二级索引的表所在的命名空间
   * @param table a table to drop a secondary index
   * // 参数说明：要删除二级索引的表名
   * @param columnName a name of the target column
   * // 参数说明：要删除索引的目标列名
   * @throws IllegalArgumentException if the table does not exist or the index does not exist
   * // 异常说明：如果表不存在或索引不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void dropIndex(String namespace, String table, String columnName) throws ExecutionException; // 核心方法：删除二级索引，由具体存储实现类提供具体逻辑

  /**
   * Drops a secondary index for the specified column of the specified table.
   * // 英文文档注释：删除指定表的指定列的二级索引（带ifExists参数的便捷方法）
   *
   * @param namespace a namespace to drop a secondary index
   * // 参数说明：要删除二级索引的表所在的命名空间
   * @param table a table to drop a secondary index
   * // 参数说明：要删除二级索引的表名
   * @param columnName a name of the target column
   * // 参数说明：要删除索引的目标列名
   * @param ifExists if set to true, the secondary index will be dropped only if it exists. If set
   *     to false, it will throw an exception if it does not exist
   * // 参数说明：如果为true，仅在索引存在时删除；如果为false，索引不存在时抛出异常
   * @throws IllegalArgumentException if the table does not exist. Or if the index does not exist if
   *     ifExists is set to false
   * // 异常说明：如果表不存在，或ifExists为false且索引不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void dropIndex(String namespace, String table, String columnName, boolean ifExists) // 默认方法：带ifExists参数的删除二级索引方法，提供幂等性支持
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    if (ifExists && !indexExists(namespace, table, columnName)) { // 如果设置了ifExists且索引不存在
      return; // 直接返回，不执行删除操作，实现幂等性
    }
    dropIndex(namespace, table, columnName); // 调用核心删除方法执行实际删除操作
  }

  /**
   * Returns true if the secondary index exists.
   * // 英文文档注释：如果二级索引存在则返回true
   *
   * @param namespace a namespace
   * // 参数说明：命名空间名称
   * @param table a table
   * // 参数说明：表名
   * @param columnName a name of the target column
   * // 参数说明：目标列名
   * @return true if the secondary index exists, false otherwise
   * // 返回值说明：如果二级索引存在返回true，否则返回false
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default boolean indexExists(String namespace, String table, String columnName) // 默认方法：检查二级索引是否存在
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表的元数据
    if (tableMetadata == null) { // 如果表元数据为null（表不存在）
      return false; // 返回false，表示索引不存在
    }
    return tableMetadata.getSecondaryIndexNames().contains(columnName); // 检查表的二级索引名称集合中是否包含指定列名
  }

  /**
   * Retrieves the table metadata of the specified table.
   * // 英文文档注释：获取指定表的元数据
   *
   * @param namespace a namespace to retrieve
   * // 参数说明：要获取的表所在的命名空间
   * @param table a table to retrieve
   * // 参数说明：要获取的表名
   * @return the table metadata of the specified table. null if the table is not found.
   * // 返回值说明：指定表的元数据，如果表未找到则返回null
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  @Nullable // 注解：标记返回值可能为null
  TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException; // 核心方法：获取表元数据，由具体存储实现类提供具体逻辑

  /**
   * Returns the names of the table belonging to the given namespace.
   * // 英文文档注释：返回给定命名空间中的所有表名
   *
   * @param namespace a namespace
   * // 参数说明：命名空间名称
   * @return a set of table names, an empty set if the namespace doesn't exist
   * // 返回值说明：表名集合，如果命名空间不存在则返回空集合
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  Set<String> getNamespaceTableNames(String namespace) throws ExecutionException; // 核心方法：获取命名空间中的所有表名，由具体存储实现类提供具体逻辑

  /**
   * Returns true if the namespace exists.
   * // 英文文档注释：如果命名空间存在则返回true
   *
   * @param namespace a namespace
   * // 参数说明：命名空间名称
   * @return true if the namespace exists, false otherwise
   * // 返回值说明：如果命名空间存在返回true，否则返回false
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  boolean namespaceExists(String namespace) throws ExecutionException; // 核心方法：检查命名空间是否存在，由具体存储实现类提供具体逻辑

  /**
   * Returns true if the table exists.
   * // 英文文档注释：如果表存在则返回true
   *
   * @param namespace a namespace
   * // 参数说明：命名空间名称
   * @param table a table
   * // 参数说明：表名
   * @return true if the table exists, false otherwise
   * // 返回值说明：如果表存在返回true，否则返回false
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default boolean tableExists(String namespace, String table) throws ExecutionException { // 默认方法：检查表是否存在
    return getNamespaceTableNames(namespace).contains(table); // 获取命名空间中的所有表名，检查是否包含指定表名
  }

  /**
   * Repairs a namespace that may be in an unknown state, such as the namespace exists in the
   * underlying storage but not its ScalarDB metadata or vice versa. This will re-create the
   * namespace and its metadata if necessary.
   * // 英文文档注释：修复可能处于未知状态的命名空间，例如命名空间存在于底层存储但ScalarDB元数据中不存在，反之亦然。如有必要将重新创建命名空间及其元数据
   *
   * @param namespace a namespace
   * // 参数说明：要修复的命名空间名称
   * @param options options to repair
   * // 参数说明：修复选项配置
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void repairNamespace(String namespace, Map<String, String> options) throws ExecutionException; // 核心方法：修复命名空间，用于处理不一致状态

  /**
   * Repairs a table that may be in an unknown state, such as the table exists in the underlying
   * storage but not its ScalarDB metadata or vice versa. This will re-create the table, its
   * secondary indexes, and their metadata if necessary.
   * // 英文文档注释：修复可能处于未知状态的表，例如表存在于底层存储但ScalarDB元数据中不存在，反之亦然。如有必要将重新创建表、其二级索引及其元数据
   *
   * @param namespace a namespace
   * // 参数说明：要修复的表所在的命名空间
   * @param table a table
   * // 参数说明：要修复的表名
   * @param metadata the metadata associated to the table to repair
   * // 参数说明：与要修复的表关联的元数据
   * @param options options to repair
   * // 参数说明：修复选项配置
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void repairTable( // 核心方法：修复表，用于处理不一致状态
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 方法参数：命名空间、表名、表元数据、选项配置
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Adds a new column to an existing table. The new column cannot be a partition or clustering key.
   * // 英文文档注释：向现有表添加新列。新列不能是分区键或聚类键
   * <br>
   * <br>
   * <strong>Attention:</strong> You should carefully consider adding a new column to a table
   * because the execution time may vary greatly depending on the underlying storage. Please plan
   * accordingly and consider the following, especially if the database runs in production:
   * // 英文文档注释：<strong>注意：</strong>你应该仔细考虑向表中添加新列，因为执行时间可能因底层存储而异。请相应地规划并考虑以下事项，尤其是在生产环境中运行数据库时：
   *
   * <ul>
   *   <li><strong>For Cosmos DB for noSQL and DynamoDB:</strong> Adding a column is almost
   *       instantaneous as the table schema is not modified. Only the table metadata stored in a
   *       separate table is updated.
   * // 英文文档注释：<li><strong>对于Cosmos DB for noSQL和DynamoDB：</strong>添加列几乎是即时的，因为不会修改表架构。只更新存储在单独表中的表元数据
   *   <li><strong>For Cassandra:</strong> Adding a column will only update the schema metadata and
   *       will not modify the existing schema records. The cluster topology is the main factor for
   *       the execution time. Changes to the schema metadata are shared to each cluster node via a
   *       gossip protocol. Because of this, the larger the cluster, the longer it will take for all
   *       nodes to be updated.
   * // 英文文档注释：<li><strong>对于Cassandra：</strong>添加列只会更新架构元数据，不会修改现有的架构记录。集群拓扑是执行时间的主要因素。架构元数据的更改通过gossip协议共享到每个集群节点。因此，集群越大，所有节点更新所需的时间越长
   *   <li><strong>For relational databases (MySQL, Oracle, etc.):</strong> Adding a column
   *       shouldn't take a long time to execute.
   * // 英文文档注释：<li><strong>对于关系型数据库（MySQL、Oracle等）：</strong>添加列的执行时间不应该很长
   * </ul>
   *
   * @param namespace the table namespace
   * // 参数说明：表所在的命名空间
   * @param table the table name
   * // 参数说明：表名
   * @param columnName the name of the new column
   * // 参数说明：新列的名称
   * @param columnType the type of the new column
   * // 参数说明：新列的数据类型
   * @throws IllegalArgumentException if the table does not exist or the column already exists
   * // 异常说明：如果表不存在或列已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void addNewColumnToTable(String namespace, String table, String columnName, DataType columnType) // 核心方法：向表中添加新列，由具体存储实现类提供具体逻辑
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Adds a new column to an existing table. The new column cannot be a partition or clustering key.
   * // 英文文档注释：向现有表添加新列。新列不能是分区键或聚类键
   * <br>
   * See {@link #addNewColumnToTable(String, String, String, DataType)} for more information.
   * // 英文文档注释：详见 {@link #addNewColumnToTable(String, String, String, DataType)} 了解更多信息
   *
   * @param namespace the table namespace
   * // 参数说明：表所在的命名空间
   * @param table the table name
   * // 参数说明：表名
   * @param columnName the name of the new column
   * // 参数说明：新列的名称
   * @param columnType the type of the new column
   * // 参数说明：新列的数据类型
   * @param encrypted whether the new column should be encrypted
   * // 参数说明：新列是否应该加密
   * @throws IllegalArgumentException if the table does not exist or the column already exists
   * // 异常说明：如果表不存在或列已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void addNewColumnToTable( // 默认方法：带encrypted参数的添加新列方法
      String namespace, String table, String columnName, DataType columnType, boolean encrypted) // 方法参数：命名空间、表名、列名、列类型、是否加密
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    if (encrypted) { // 如果要求加密
      throw new UnsupportedOperationException(CoreError.ENCRYPTION_NOT_ENABLED.buildMessage()); // 抛出不支持的操作异常，提示加密未启用
    } else { // 如果不要求加密
      addNewColumnToTable(namespace, table, columnName, columnType); // 调用不带encrypted参数的核心方法执行添加列操作
    }
  }

  /**
   * Adds a new column to an existing table. The new column cannot be a partition or clustering key.
   * // 英文文档注释：向现有表添加新列。新列不能是分区键或聚类键
   * <br>
   * See {@link #addNewColumnToTable(String, String, String, DataType)} for more information.
   * // 英文文档注释：详见 {@link #addNewColumnToTable(String, String, String, DataType)} 了解更多信息
   *
   * @param namespace the table namespace
   * // 参数说明：表所在的命名空间
   * @param table the table name
   * // 参数说明：表名
   * @param columnName the name of the new column
   * // 参数说明：新列的名称
   * @param columnType the type of the new column
   * // 参数说明：新列的数据类型
   * @param encrypted whether the new column should be encrypted
   * // 参数说明：新列是否应该加密
   * @param ifNotExists if set to true, the column will be added only if it does not exist already.
   *     If set to false, it will throw an exception if it already exists
   * // 参数说明：如果为true，仅在列不存在时添加；如果为false，列已存在时抛出异常
   * @throws IllegalArgumentException if the table does not exist
   * // 异常说明：如果表不存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void addNewColumnToTable( // 默认方法：带encrypted和ifNotExists参数的添加新列方法，提供幂等性支持
      String namespace, // 参数：命名空间名称
      String table, // 参数：表名
      String columnName, // 参数：列名
      DataType columnType, // 参数：列类型
      boolean encrypted, // 参数：是否加密
      boolean ifNotExists) // 参数：是否仅在列不存在时添加
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    if (encrypted) { // 如果要求加密
      throw new UnsupportedOperationException(CoreError.ENCRYPTION_NOT_ENABLED.buildMessage()); // 抛出不支持的操作异常，提示加密未启用
    }
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表的元数据
    if (tableMetadata == null) { // 如果表元数据为null（表不存在）
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table))); // 使用工具方法构建完整的表名错误消息
    }
    if (ifNotExists && tableMetadata.getColumnNames().contains(columnName)) { // 如果设置了ifNotExists且列已存在
      return; // 直接返回，不执行添加操作，实现幂等性
    }
    addNewColumnToTable(namespace, table, columnName, columnType); // 调用核心方法执行添加列操作
  }

  /**
   * Drops a column from an existing table. The column cannot be a partition key or a clustering
   * key.
   * // 英文文档注释：从现有表中删除列。该列不能是分区键或聚类键
   *
   * @param namespace the table namespace
   * // 参数说明：表所在的命名空间
   * @param table the table name
   * // 参数说明：表名
   * @param columnName the name of the column to drop
   * // 参数说明：要删除的列名
   * @throws IllegalArgumentException if the table or column does not exist, or the column is a
   *     partition key column or clustering key column
   * // 异常说明：如果表或列不存在，或列是分区键列或聚类键列则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void dropColumnFromTable(String namespace, String table, String columnName) // 核心方法：从表中删除列，由具体存储实现类提供具体逻辑
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Drops a column from an existing table. The column cannot be a partition key or a clustering
   * key.
   * // 英文文档注释：从现有表中删除列。该列不能是分区键或聚类键
   *
   * @param namespace the table namespace
   * // 参数说明：表所在的命名空间
   * @param table the table name
   * // 参数说明：表名
   * @param columnName the name of the column to drop
   * // 参数说明：要删除的列名
   * @param IfExists if set to true, the column will be dropped only if it exists. If set to false,
   *     it will throw an exception if it does not exist
   * // 参数说明：如果为true，仅在列存在时删除；如果为false，列不存在时抛出异常
   * @throws IllegalArgumentException if the table does not exist, or the column is a partition key
   *     column or clustering key column
   * // 异常说明：如果表不存在，或列是分区键列或聚类键列则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void dropColumnFromTable( // 默认方法：带IfExists参数的删除列方法，提供幂等性支持
      String namespace, String table, String columnName, boolean IfExists) // 方法参数：命名空间、表名、列名、ifExists标志
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表的元数据
    if (tableMetadata == null) { // 如果表元数据为null（表不存在）
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.TABLE_NOT_FOUND.buildMessage(ScalarDbUtils.getFullTableName(namespace, table))); // 使用工具方法构建完整的表名错误消息
    }
    if (IfExists && !tableMetadata.getColumnNames().contains(columnName)) { // 如果设置了IfExists且列不存在
      return; // 直接返回，不执行删除操作，实现幂等性
    }
    dropColumnFromTable(namespace, table, columnName); // 调用核心删除方法执行实际删除操作
  }

  /**
   * Renames an existing column of an existing table.
   * // 英文文档注释：重命名现有表的现有列
   *
   * @param namespace the table namespace
   * // 参数说明：表所在的命名空间
   * @param table the table name
   * // 参数说明：表名
   * @param oldColumnName the current name of the column to rename
   * // 参数说明：要重命名的列的当前名称
   * @param newColumnName the new name of the column
   * // 参数说明：列的新名称
   * @throws IllegalArgumentException if the table or the old column does not exist or the new
   *     column already exists
   * // 异常说明：如果表或旧列不存在，或新列已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void renameColumn(String namespace, String table, String oldColumnName, String newColumnName) // 核心方法：重命名列，由具体存储实现类提供具体逻辑
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Alters the data type of existing column of an existing table.
   * // 英文文档注释：修改现有表的现有列的数据类型
   *
   * @param namespace the table namespace
   * // 参数说明：表所在的命名空间
   * @param table the table name
   * // 参数说明：表名
   * @param columnName the name of the column to alter
   * // 参数说明：要修改的列名
   * @param newColumnType the new data type of the column
   * // 参数说明：列的新数据类型
   * @throws IllegalArgumentException if the table or the column does not exist, if the column is a
   *     primary key column or the index key column, or if the data type conversion is not supported
   * // 异常说明：如果表或列不存在，或列是主键列或索引键列，或不支持数据类型转换则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void alterColumnType(String namespace, String table, String columnName, DataType newColumnType) // 核心方法：修改列的数据类型，由具体存储实现类提供具体逻辑
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Renames an existing table.
   * // 英文文档注释：重命名现有表
   *
   * @param namespace the table namespace
   * // 参数说明：表所在的命名空间
   * @param oldTableName the current name of the table to rename
   * // 参数说明：要重命名的表的当前名称
   * @param newTableName the new name of the table
   * // 参数说明：表的新名称
   * @throws IllegalArgumentException if the table to rename does not exist or the table with the
   *     new name already exists
   * // 异常说明：如果要重命名的表不存在或新名称的表已存在则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void renameTable(String namespace, String oldTableName, String newTableName) // 核心方法：重命名表，由具体存储实现类提供具体逻辑
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Imports an existing table that is not managed by ScalarDB.
   * // 英文文档注释：导入一个不由ScalarDB管理的现有表
   *
   * @param namespace an existing namespace
   * // 参数说明：已存在的命名空间
   * @param table an existing table
   * // 参数说明：已存在的表
   * @param options options to import
   * // 参数说明：导入选项配置
   * @throws IllegalArgumentException if the table is already managed by ScalarDB, if the target
   *     table does not exist, or if the table does not meet the requirement of ScalarDB table
   * // 异常说明：如果表已由ScalarDB管理，或目标表不存在，或表不符合ScalarDB表的要求则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  default void importTable(String namespace, String table, Map<String, String> options) // 默认方法：导入表（不带overrideColumnsType参数）
      throws ExecutionException { // 方法签名声明可能抛出执行异常
    importTable(namespace, table, options, Collections.emptyMap()); // 调用带overrideColumnsType的重载方法，传入空的列类型映射
  }

  /**
   * Imports an existing table that is not managed by ScalarDB.
   * // 英文文档注释：导入一个不由ScalarDB管理的现有表
   *
   * @param namespace an existing namespace
   * // 参数说明：已存在的命名空间
   * @param table an existing table
   * // 参数说明：已存在的表
   * @param options options to import
   * // 参数说明：导入选项配置
   * @param overrideColumnsType a map of column data type by column name. Only set the column for
   *     which you want to override the default data type mapping.
   * // 参数说明：按列名映射的列数据类型映射。仅设置要覆盖默认数据类型映射的列
   * @throws IllegalArgumentException if the table is already managed by ScalarDB, if the target
   *     table does not exist, or if the table does not meet the requirement of ScalarDB table
   * // 异常说明：如果表已由ScalarDB管理，或目标表不存在，或表不符合ScalarDB表的要求则抛出非法参数异常
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void importTable( // 核心方法：导入表，由具体存储实现类提供具体逻辑
      String namespace, // 参数：命名空间名称
      String table, // 参数：表名
      Map<String, String> options, // 参数：导入选项配置
      Map<String, DataType> overrideColumnsType) // 参数：列数据类型覆盖映射
      throws ExecutionException; // 方法签名声明可能抛出执行异常

  /**
   * Returns the names of the existing namespaces created through Scalar DB.
   * // 英文文档注释：返回通过ScalarDB创建的现有命名空间的名称
   *
   * @return a set of namespaces names, an empty set if no namespaces exist
   * // 返回值说明：命名空间名称集合，如果不存在命名空间则返回空集合
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  Set<String> getNamespaceNames() throws ExecutionException; // 核心方法：获取所有命名空间名称，由具体存储实现类提供具体逻辑

  /**
   * Upgrades the ScalarDB environment to support the latest version of the ScalarDB API. Typically,
   * as indicated in the release notes, you will need to run this method after updating the ScalarDB
   * version that your application environment uses.
   * // 英文文档注释：升级ScalarDB环境以支持最新版本的ScalarDB API。通常，如发行说明中所述，在更新应用程序环境使用的ScalarDB版本后，需要运行此方法
   *
   * @param options options to upgrade
   * // 参数说明：升级选项配置
   * @throws ExecutionException if the operation fails
   * // 异常说明：如果操作失败则抛出执行异常
   */
  void upgrade(Map<String, String> options) throws ExecutionException; // 核心方法：升级ScalarDB环境，用于版本升级
} // 接口定义结束