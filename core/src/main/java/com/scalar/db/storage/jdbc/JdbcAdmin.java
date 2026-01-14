package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明，包含JDBC相关的存储实现类

import static com.scalar.db.storage.jdbc.JdbcUtils.getJdbcType; // 静态导入JdbcUtils工具类的getJdbcType方法，用于获取JDBC类型

import static com.scalar.db.util.ScalarDbUtils.getFullTableName; // 静态导入ScalarDbUtils工具类的getFullTableName方法，用于获取完整的表名

import com.google.common.annotations.VisibleForTesting; // 导入Google Guava的测试可见性注解，用于标记测试中需要访问的方法

import com.google.common.base.Strings; // 导入Google Guava的Strings工具类，用于字符串操作

import com.google.common.collect.Iterables; // 导入Google Guava的Iterables工具类，用于集合迭代操作

import com.google.common.collect.Sets; // 导入Google Guava的Sets工具类，用于集合创建和操作

import com.google.inject.Inject; // 导入Google Guice的Inject注解，用于依赖注入

import com.scalar.db.api.DistributedStorageAdmin; // 导入ScalarDB的分布式存储管理接口

import com.scalar.db.api.Scan.Ordering.Order; // 导入Scan扫描操作的排序枚举Order

import com.scalar.db.api.StorageInfo; // 导入ScalarDB的存储信息类

import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据类

import com.scalar.db.api.VirtualTableInfo; // 导入ScalarDB的虚拟表信息类

import com.scalar.db.api.VirtualTableJoinType; // 导入ScalarDB的虚拟表连接类型枚举

import com.scalar.db.common.CoreError; // 导入ScalarDB的核心错误类

import com.scalar.db.common.StorageInfoImpl; // 导入ScalarDB的存储信息实现类

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类

import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的存储执行异常类

import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs的抑制警告注解

import java.sql.Connection; // 导入JDBC的Connection接口，用于数据库连接

import java.sql.DatabaseMetaData; // 导入JDBC的DatabaseMetaData接口，用于获取数据库元数据

import java.sql.PreparedStatement; // 导入JDBC的PreparedStatement接口，用于预编译SQL语句

import java.sql.ResultSet; // 导入JDBC的ResultSet接口，用于表示查询结果集

import java.sql.SQLException; // 导入JDBC的SQLException类，表示SQL异常

import java.sql.SQLWarning; // 导入JDBC的SQLWarning类，表示SQL警告

import java.sql.Statement; // 导入JDBC的Statement接口，用于执行SQL语句

import java.util.Collections; // 导入Java的Collections工具类，用于集合操作

import java.util.HashSet; // 导入Java的HashSet类，用于哈希集合

import java.util.LinkedHashSet; // 导入Java的LinkedHashSet类，用于保持插入顺序的哈希集合

import java.util.List; // 导入Java的List接口，用于列表集合

import java.util.Map; // 导入Java的Map接口，用于键值对映射

import java.util.Optional; // 导入Java的Optional类，用于可能为空的值

import java.util.Set; // 导入Java的Set接口，用于集合

import java.util.stream.Collectors; // 导入Java的Stream Collectors工具类，用于流收集操作

import javax.annotation.Nullable; // 导入javax的Nullable注解，用于标记可能为null的参数或返回值

import javax.annotation.concurrent.ThreadSafe; // 导入javax的ThreadSafe注解，用于标记线程安全的类

import org.apache.commons.dbcp2.BasicDataSource; // 导入Apache Commons DBCP2的BasicDataSource类，用于数据库连接池

import org.slf4j.Logger; // 导入SLF4J的Logger接口，用于日志记录

import org.slf4j.LoggerFactory; // 导入SLF4J的LoggerFactory类，用于创建Logger实例

@SuppressFBWarnings("OBL_UNSATISFIED_OBLIGATION") // 抑制FindBugs关于未满足义务的警告

@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class JdbcAdmin implements DistributedStorageAdmin { // JdbcAdmin类实现了DistributedStorageAdmin接口，负责JDBC数据库的管理操作，包括命名空间、表、索引等的创建、删除、查询等，是线程安全的
  private static final Logger logger = LoggerFactory.getLogger(JdbcAdmin.class); // 创建SLF4J日志记录器，用于记录JdbcAdmin类的日志信息

  @VisibleForTesting static final String JDBC_COL_COLUMN_NAME = "COLUMN_NAME"; // 测试可见的静态常量，JDBC结果集中的列名字段名

  @VisibleForTesting static final String JDBC_COL_DATA_TYPE = "DATA_TYPE"; // 测试可见的静态常量，JDBC结果集中的数据类型字段名

  @VisibleForTesting static final String JDBC_COL_TYPE_NAME = "TYPE_NAME"; // 测试可见的静态常量，JDBC结果集中的类型名称字段名

  @VisibleForTesting static final String JDBC_COL_COLUMN_SIZE = "COLUMN_SIZE"; // 测试可见的静态常量，JDBC结果集中的列大小字段名

  @VisibleForTesting static final String JDBC_COL_DECIMAL_DIGITS = "DECIMAL_DIGITS"; // 测试可见的静态常量，JDBC结果集中的小数位数字段名

  private static final String INDEX_NAME_PREFIX = "index"; // 私有静态常量，索引名称的前缀，用于生成索引名

  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，封装了不同数据库的SQL语法差异处理逻辑

  private final BasicDataSource dataSource; // 数据库连接池对象，用于获取数据库连接

  private final String metadataSchema; // 元数据schema名称，用于存储ScalarDB的元数据表

  private final TableMetadataService tableMetadataService; // 表元数据服务对象，负责表元数据的CRUD操作

  private final NamespaceMetadataService namespaceMetadataService; // 命名空间元数据服务对象，负责命名空间元数据的CRUD操作

  private final VirtualTableMetadataService virtualTableMetadataService; // 虚拟表元数据服务对象，负责虚拟表元数据的CRUD操作

  @Inject // 使用Guice依赖注入构造函数
  public JdbcAdmin(DatabaseConfig databaseConfig) { // 构造函数，通过数据库配置初始化JdbcAdmin实例
    JdbcConfig config = new JdbcConfig(databaseConfig); // 将DatabaseConfig转换为JdbcConfig，包含JDBC特定的配置信息

    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建关系型数据库引擎策略对象，处理不同数据库的SQL语法差异

    dataSource = JdbcUtils.initDataSourceForAdmin(config, rdbEngine); // 初始化管理操作专用的数据库连接池

    metadataSchema = config.getMetadataSchema(); // 获取元数据schema名称，用于存储ScalarDB的元数据

    tableMetadataService = new TableMetadataService(metadataSchema, rdbEngine); // 创建表元数据服务对象，用于管理表元数据

    namespaceMetadataService = new NamespaceMetadataService(metadataSchema, rdbEngine); // 创建命名空间元数据服务对象，用于管理命名空间元数据

    virtualTableMetadataService = new VirtualTableMetadataService(metadataSchema, rdbEngine); // 创建虚拟表元数据服务对象，用于管理虚拟表元数据
  }

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露可变内部状态的警告
  public JdbcAdmin(BasicDataSource dataSource, JdbcConfig config) { // 构造函数，直接使用传入的数据库连接池和JDBC配置
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建关系型数据库引擎策略对象

    this.dataSource = dataSource; // 使用传入的数据库连接池

    metadataSchema = config.getMetadataSchema(); // 获取元数据schema名称

    tableMetadataService = new TableMetadataService(metadataSchema, rdbEngine); // 创建表元数据服务对象

    namespaceMetadataService = new NamespaceMetadataService(metadataSchema, rdbEngine); // 创建命名空间元数据服务对象

    virtualTableMetadataService = new VirtualTableMetadataService(metadataSchema, rdbEngine); // 创建虚拟表元数据服务对象
  }

  @VisibleForTesting // 标记为测试可见的构造函数
  JdbcAdmin(
      BasicDataSource dataSource, // 数据库连接池对象
      JdbcConfig config, // JDBC配置对象
      VirtualTableMetadataService virtualTableMetadataService) { // 虚拟表元数据服务对象
    rdbEngine = RdbEngineFactory.create(config); // 创建关系型数据库引擎策略对象

    this.dataSource = dataSource; // 使用传入的数据库连接池

    metadataSchema = config.getMetadataSchema(); // 获取元数据schema名称

    tableMetadataService = new TableMetadataService(metadataSchema, rdbEngine); // 创建表元数据服务对象

    namespaceMetadataService = new NamespaceMetadataService(metadataSchema, rdbEngine); // 创建命名空间元数据服务对象

    this.virtualTableMetadataService = virtualTableMetadataService; // 使用传入的虚拟表元数据服务对象
  }

  @VisibleForTesting // 标记为测试可见的构造函数
  JdbcAdmin(
      BasicDataSource dataSource, // 数据库连接池对象
      JdbcConfig config, // JDBC配置对象
      TableMetadataService tableMetadataService, // 表元数据服务对象
      NamespaceMetadataService namespaceMetadataService, // 命名空间元数据服务对象
      VirtualTableMetadataService virtualTableMetadataService) { // 虚拟表元数据服务对象
    rdbEngine = RdbEngineFactory.create(config); // 创建关系型数据库引擎策略对象

    this.dataSource = dataSource; // 使用传入的数据库连接池

    metadataSchema = config.getMetadataSchema(); // 获取元数据schema名称

    this.tableMetadataService = tableMetadataService; // 使用传入的表元数据服务对象

    this.namespaceMetadataService = namespaceMetadataService; // 使用传入的命名空间元数据服务对象

    this.virtualTableMetadataService = virtualTableMetadataService; // 使用传入的虚拟表元数据服务对象
  }

  private static boolean hasDescClusteringOrder(TableMetadata metadata) { // 私有静态方法，检查表元数据中是否有降序排列的聚簇键
    return metadata.getClusteringKeyNames().stream() // 获取所有聚簇键名称并转换为流
        .anyMatch(c -> metadata.getClusteringOrder(c) == Order.DESC); // 检查是否有任何一个聚簇键的排序顺序为降序
  }

  @VisibleForTesting // 标记为测试可见的静态方法
  static boolean hasDifferentClusteringOrders(TableMetadata metadata) { // 检查表元数据中的聚簇键是否有不同的排序顺序（既有升序又有降序）
    boolean hasAscOrder = false; // 标记是否存在升序排序的聚簇键

    boolean hasDescOrder = false; // 标记是否存在降序排序的聚簇键

    for (Order order : metadata.getClusteringOrders().values()) { // 遍历所有聚簇键的排序顺序
      if (order == Order.ASC) { // 如果是升序
        hasAscOrder = true; // 设置升序标记为true
      } else { // 否则是降序
        hasDescOrder = true; // 设置降序标记为true
      }
    }
    return hasAscOrder && hasDescOrder; // 返回是否同时存在升序和降序排序
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void createNamespace(String namespace, Map<String, String> options) // 创建命名空间（schema）
      throws ExecutionException { // 可能抛出执行异常
    rdbEngine.throwIfInvalidNamespaceName(namespace); // 检查命名空间名称是否有效，如果无效则抛出异常

    try (Connection connection = dataSource.getConnection()) { // 使用try-with-resources获取数据库连接，确保连接自动关闭
      execute(connection, rdbEngine.createSchemaSqls(namespace)); // 执行创建schema的SQL语句

      createMetadataSchemaIfNotExists(connection); // 如果元数据schema不存在则创建

      createNamespacesTableIfNotExists(connection); // 如果命名空间表不存在则创建

      namespaceMetadataService.insertIntoNamespacesTable(connection, namespace); // 将命名空间信息插入到命名空间表中
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException("Creating the " + namespace + " schema failed", e); // 抛出执行异常，包含错误信息
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void createTable(
      String namespace, // 命名空间名称
      String table, // 表名称
      TableMetadata metadata, // 表元数据
      Map<String, String> options) // 选项参数
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      createMetadataSchemaIfNotExists(connection); // 如果元数据schema不存在则创建

      createTableInternal(connection, namespace, table, metadata, false); // 调用内部方法创建表

      addTableMetadata(connection, namespace, table, metadata, true, false); // 添加表元数据到元数据表
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Creating the " + getFullTableName(namespace, table) + " table failed ", e); // 包含完整的表名和异常信息
    }
  }

  @VisibleForTesting // 标记为测试可见的方法
  void createTableInternal(
      Connection connection, // 数据库连接
      String schema, // schema名称
      String table, // 表名称
      TableMetadata metadata, // 表元数据
      boolean ifNotExists) // 是否使用IF NOT EXISTS语法
      throws SQLException { // 可能抛出SQL异常
    rdbEngine.throwIfInvalidTableName(table); // 检查表名是否有效

    String createTableStatement = "CREATE TABLE " + encloseFullTableName(schema, table) + "("; // 开始构建CREATE TABLE语句

    // Order the columns for their creation by (partition keys >> clustering keys >> other columns)
    // 按照分区键、聚簇键、其他列的顺序排列列
    LinkedHashSet<String> sortedColumnNames = // 创建保持插入顺序的集合
        Sets.newLinkedHashSet( // 创建LinkedHashSet
            Iterables.concat( // 连接多个可迭代对象
                metadata.getPartitionKeyNames(), // 分区键名称
                metadata.getClusteringKeyNames(), // 聚簇键名称
                metadata.getColumnNames())); // 所有列名称

    // Add columns definition
    // 添加列定义
    createTableStatement += // 追加列定义到CREATE TABLE语句
        sortedColumnNames.stream() // 将排序后的列名转换为流
            .map( // 映射每个列名为列定义
                columnName -> // 列名
                    enclose(columnName) + " " + getVendorDbColumnType(metadata, columnName)) // 列名（带引号）+ 空格 + 数据库特定的列类型
            .collect(Collectors.joining(",")); // 用逗号连接所有列定义

    // Add primary key definition
    // 添加主键定义
    createTableStatement += // 追加主键定义
        ", " // 添加逗号和空格
            + rdbEngine.createTableInternalPrimaryKeyClause( // 调用数据库引擎生成主键子句
                hasDescClusteringOrder(metadata), metadata); // 传入是否有降序聚簇键和表元数据

    createTable(connection, createTableStatement, ifNotExists); // 执行CREATE TABLE语句

    createTableInternalSqlsAfterCreateTable(connection, schema, table, metadata, ifNotExists); // 在创建表后执行额外的SQL语句

    createIndex(connection, schema, table, metadata, ifNotExists); // 创建二级索引
  }

  private void createTableInternalSqlsAfterCreateTable(
      Connection connection, // 数据库连接
      String schema, // schema名称
      String table, // 表名称
      TableMetadata metadata, // 表元数据
      boolean ifNotExists) // 是否使用IF NOT EXISTS语法
      throws SQLException { // 可能抛出SQL异常
    String[] stmts = // 获取创建表后需要执行的额外SQL语句数组
        rdbEngine.createTableInternalSqlsAfterCreateTable( // 调用数据库引擎生成额外的SQL语句
            hasDifferentClusteringOrders(metadata), schema, table, metadata, ifNotExists); // 传入是否有不同排序的聚簇键等参数

    try { // 尝试执行SQL语句
      execute(connection, stmts, ifNotExists ? null : rdbEngine::throwIfDuplicatedIndexWarning); // 执行SQL语句，如果不是IF NOT EXISTS模式则处理重复索引警告
    } catch (SQLException e) { // 捕获SQL异常
      if (!(ifNotExists && rdbEngine.isDuplicateIndexError(e))) { // 如果不是IF NOT EXISTS模式或者不是重复索引错误
        throw e; // 重新抛出异常
      }
    }
  }

  private void createIndex(
      Connection connection, // 数据库连接
      String schema, // schema名称
      String table, // 表名称
      TableMetadata metadata, // 表元数据
      boolean ifNotExists) // 是否使用IF NOT EXISTS语法
      throws SQLException { // 可能抛出SQL异常
    for (String indexedColumn : metadata.getSecondaryIndexNames()) { // 遍历所有需要创建索引的列
      createIndex(connection, schema, table, indexedColumn, ifNotExists); // 为每个列创建索引
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      VirtualTableInfo virtualTableInfo = // 获取虚拟表信息
          virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table); // 从虚拟表元数据服务中获取

      if (virtualTableInfo != null) { // 如果是虚拟表
        // For a virtual table
        // 对于虚拟表

        // Drop the virtual table view
        // 删除虚拟表视图
        dropVirtualTableView(connection, namespace, table); // 删除虚拟表的视图

        // Delete its metadata
        // 删除其元数据
        virtualTableMetadataService.deleteFromVirtualTablesTable(connection, namespace, table); // 从虚拟表元数据表中删除

        virtualTableMetadataService.deleteVirtualTablesTableIfEmpty(connection); // 如果虚拟表元数据表为空则删除

        return; // 返回
      }

      List<VirtualTableInfo> virtualTableInfos = // 获取以该表为源表的所有虚拟表信息
          virtualTableMetadataService.getVirtualTableInfosBySourceTable( // 从虚拟表元数据服务中获取
              connection, namespace, table); // 传入连接、命名空间和表名

      if (!virtualTableInfos.isEmpty()) { // 如果存在以该表为源表的虚拟表
        // For a source table of virtual tables
        // 对于虚拟表的源表
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.SOURCE_TABLES_CANNOT_BE_DROPPED_WHILE_VIRTUAL_TABLES_EXIST.buildMessage( // 构建错误消息
                getFullTableName(namespace, table), // 完整的表名
                virtualTableInfos.stream() // 将虚拟表信息列表转换为流
                    .map(v -> getFullTableName(v.getNamespaceName(), v.getTableName())) // 映射为完整的表名
                    .collect(Collectors.joining(",")))); // 用逗号连接所有虚拟表名
      }

      // For a regular table
      // 对于普通表
      dropTableInternal(connection, namespace, table); // 调用内部方法删除表

      tableMetadataService.deleteTableMetadata(connection, namespace, table, true); // 删除表的元数据
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Dropping the " + getFullTableName(namespace, table) + " table failed", e); // 包含错误信息
    }
  }

  private void dropTableInternal(Connection connection, String schema, String table) // 内部方法，删除表
      throws SQLException { // 可能抛出SQL异常
    String dropTableStatement = "DROP TABLE " + encloseFullTableName(schema, table); // 构建DROP TABLE语句

    execute(connection, dropTableStatement); // 执行DROP TABLE语句
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      Set<String> remainingTables = getInternalTableNames(connection, namespace); // 获取命名空间中剩余的内部表名

      if (!remainingTables.isEmpty()) { // 如果还有剩余的表
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.NAMESPACE_WITH_NON_SCALARDB_TABLES_CANNOT_BE_DROPPED.buildMessage( // 构建错误消息
                namespace, remainingTables)); // 传入命名空间和剩余表名
      }
      execute(connection, rdbEngine.dropNamespaceSql(namespace)); // 执行删除schema的SQL语句

      namespaceMetadataService.deleteFromNamespacesTable(connection, namespace); // 从命名空间元数据表中删除

      namespaceMetadataService.deleteNamespacesTableIfEmpty(connection); // 如果命名空间元数据表为空则删除

      deleteMetadataSchemaIfEmpty(connection); // 如果元数据schema为空则删除
    } catch (SQLException e) { // 捕获SQL异常
      rdbEngine.dropNamespaceTranslateSQLException(e, namespace); // 翻译并处理SQL异常
    }
  }

  private Set<String> getInternalTableNames(Connection connection, String namespace) // 获取命名空间中的内部表名
      throws SQLException { // 可能抛出SQL异常
    String sql = rdbEngine.getTableNamesInNamespaceSql(); // 获取查询命名空间中表名的SQL语句

    if (Strings.isNullOrEmpty(sql)) { // 如果SQL语句为空
      return Collections.emptySet(); // 返回空集合
    }
    Set<String> tableNames = new HashSet<>(); // 创建用于存储表名的集合

    try (PreparedStatement statement = connection.prepareStatement(sql)) { // 创建预编译语句
      statement.setString(1, namespace); // 设置第一个参数为命名空间名称

      try (ResultSet resultSet = statement.executeQuery()) { // 执行查询并获取结果集
        while (resultSet.next()) { // 遍历结果集
          tableNames.add(resultSet.getString(1)); // 将第一列的值（表名）添加到集合中
        }
      }
    }
    return tableNames; // 返回表名集合
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表数据
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      VirtualTableInfo virtualTableInfo = // 获取虚拟表信息
          virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table); // 从虚拟表元数据服务中获取

      if (virtualTableInfo != null) { // 如果是虚拟表
        // For a virtual table
        // 对于虚拟表

        // truncate the source tables
        // 清空源表数据
        execute( // 执行SQL语句
            connection, // 数据库连接
            rdbEngine.truncateTableSql( // 获取TRUNCATE TABLE语句
                virtualTableInfo.getLeftSourceNamespaceName(), // 左源表命名空间
                virtualTableInfo.getLeftSourceTableName())); // 左源表名称

        execute( // 执行SQL语句
            connection, // 数据库连接
            rdbEngine.truncateTableSql( // 获取TRUNCATE TABLE语句
                virtualTableInfo.getRightSourceNamespaceName(), // 右源表命名空间
                virtualTableInfo.getRightSourceTableName())); // 右源表名称

        return; // 返回
      }

      // For a regular table
      // 对于普通表
      String truncateTableStatement = rdbEngine.truncateTableSql(namespace, table); // 获取TRUNCATE TABLE语句

      execute(connection, truncateTableStatement); // 执行TRUNCATE TABLE语句
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Truncating the " + getFullTableName(namespace, table) + " table failed", e); // 包含错误信息
    }
  }

  @Nullable // 标记返回值可能为null
  @Override // 重写DistributedStorageAdmin接口的方法
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表元数据
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      rdbEngine.setConnectionToReadOnly(connection, true); // 设置连接为只读模式

      // If it's a regular table, return its metadata
      // 如果是普通表，返回其元数据
      TableMetadata tableMetadata = // 获取表元数据
          tableMetadataService.getTableMetadata(connection, namespace, table); // 从表元数据服务中获取

      if (tableMetadata != null) { // 如果表元数据存在
        return tableMetadata; // 返回表元数据
      }

      // If it's a virtual table, merge the source table metadata and return it
      // 如果是虚拟表，合并源表元数据并返回
      VirtualTableInfo virtualTableInfo = // 获取虚拟表信息
          virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table); // 从虚拟表元数据服务中获取

      if (virtualTableInfo != null) { // 如果是虚拟表
        TableMetadata leftSourceTableMetadata = // 获取左源表元数据
            tableMetadataService.getTableMetadata( // 从表元数据服务中获取
                connection, // 数据库连接
                virtualTableInfo.getLeftSourceNamespaceName(), // 左源表命名空间
                virtualTableInfo.getLeftSourceTableName()); // 左源表名称

        TableMetadata rightSourceTableMetadata = // 获取右源表元数据
            tableMetadataService.getTableMetadata( // 从表元数据服务中获取
                connection, // 数据库连接
                virtualTableInfo.getRightSourceNamespaceName(), // 右源表命名空间
                virtualTableInfo.getRightSourceTableName()); // 右源表名称

        assert leftSourceTableMetadata != null && rightSourceTableMetadata != null; // 断言两个源表元数据都不为null

        return mergeSourceTableMetadata(leftSourceTableMetadata, rightSourceTableMetadata); // 合并两个源表的元数据并返回
      }

      return null; // 返回null（表不存在）
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Getting a table metadata for the " // 错误消息
              + getFullTableName(namespace, table) // 完整表名
              + " table failed", // 错误消息
          e); // 异常对象
    }
  }

  private TableMetadata mergeSourceTableMetadata( // 私有方法，合并源表元数据
      TableMetadata leftSourceTableMetadata, // 左源表元数据
      TableMetadata rightSourceTableMetadata) { // 右源表元数据
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建表元数据构建器

    // Add partition keys from the left source table (both tables should have the same partition
    // keys)
    // 从左源表添加分区键（两个表应该有相同的分区键）
    for (String partitionKey : leftSourceTableMetadata.getPartitionKeyNames()) { // 遍历左源表的分区键
      builder.addPartitionKey(partitionKey); // 添加分区键到构建器
    }

    // Add clustering keys with their ordering from the left source table (both tables should have
    // the same clustering keys)
    // 从左源表添加聚簇键及其排序顺序（两个表应该有相同的聚簇键）
    for (String clusteringKey : leftSourceTableMetadata.getClusteringKeyNames()) { // 遍历左源表的聚簇键
      builder.addClusteringKey( // 添加聚簇键到构建器
          clusteringKey, leftSourceTableMetadata.getClusteringOrder(clusteringKey)); // 传入聚簇键名称和排序顺序
    }

    // Get primary key columns to avoid duplicates
    // 获取主键列以避免重复
    Set<String> primaryKeyColumns = // 创建主键列集合
        Sets.newHashSet( // 创建哈希集合
            Iterables.concat( // 连接两个可迭代对象
                leftSourceTableMetadata.getPartitionKeyNames(), // 分区键名称
                leftSourceTableMetadata.getClusteringKeyNames())); // 聚簇键名称

    // Add all columns from the left source table
    // 添加左源表的所有列
    for (String columnName : leftSourceTableMetadata.getColumnNames()) { // 遍历左源表的所有列名
      builder.addColumn(columnName, leftSourceTableMetadata.getColumnDataType(columnName)); // 添加列名和数据类型到构建器
    }

    // Add non-primary key columns from the right source table
    // 添加右源表的非主键列
    for (String columnName : rightSourceTableMetadata.getColumnNames()) { // 遍历右源表的所有列名
      if (!primaryKeyColumns.contains(columnName)) { // 如果列不是主键列
        builder.addColumn(columnName, rightSourceTableMetadata.getColumnDataType(columnName)); // 添加列名和数据类型到构建器
      }
    }

    // Add secondary indexes from both tables
    // 添加两个表的二级索引
    for (String secondaryIndex : leftSourceTableMetadata.getSecondaryIndexNames()) { // 遍历左源表的二级索引
      builder.addSecondaryIndex(secondaryIndex); // 添加二级索引到构建器
    }
    for (String secondaryIndex : rightSourceTableMetadata.getSecondaryIndexNames()) { // 遍历右源表的二级索引
      builder.addSecondaryIndex(secondaryIndex); // 添加二级索引到构建器
    }

    return builder.build(); // 构建并返回合并后的表元数据
  }

  @VisibleForTesting // 标记为测试可见的方法
  TableMetadata getImportTableMetadata( // 获取导入表的元数据
      String namespace, // 命名空间名称
      String table, // 表名称
      Map<String, DataType> overrideColumnsType) // 覆盖列类型的映射
      throws ExecutionException { // 可能抛出执行异常
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建表元数据构建器

    boolean primaryKeyExists = false; // 标记是否存在主键

    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      rdbEngine.setConnectionToReadOnly(connection, true); // 设置连接为只读模式

      String catalogName = rdbEngine.getCatalogName(namespace); // 获取目录名称

      String schemaName = rdbEngine.getSchemaName(namespace); // 获取schema名称

      if (!internalTableExists(connection, namespace, table)) { // 如果表不存在
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.TABLE_NOT_FOUND.buildMessage(getFullTableName(namespace, table))); // 构建表不存在的错误消息
      }

      DatabaseMetaData metadata = connection.getMetaData(); // 获取数据库元数据

      ResultSet resultSet = metadata.getPrimaryKeys(catalogName, schemaName, table); // 获取主键信息

      while (resultSet.next()) { // 遍历主键结果集
        primaryKeyExists = true; // 标记存在主键

        String columnName = resultSet.getString(JDBC_COL_COLUMN_NAME); // 获取列名

        builder.addPartitionKey(columnName); // 添加分区键到构建器
      }

      if (!primaryKeyExists) { // 如果不存在主键
        throw new IllegalStateException( // 抛出非法状态异常
            CoreError.JDBC_IMPORT_TABLE_WITHOUT_PRIMARY_KEY.buildMessage( // 构建导入表没有主键的错误消息
                getFullTableName(namespace, table))); // 传入完整表名
      }

      resultSet = metadata.getColumns(catalogName, schemaName, table, "%"); // 获取列信息

      while (resultSet.next()) { // 遍历列结果集
        String columnName = resultSet.getString(JDBC_COL_COLUMN_NAME); // 获取列名

        DataType overrideDataType = overrideColumnsType.get(columnName); // 获取覆盖的数据类型

        DataType dataType = // 获取数据类型
            rdbEngine.getDataTypeForScalarDb( // 调用数据库引擎获取ScalarDB数据类型
                getJdbcType(resultSet.getInt(JDBC_COL_DATA_TYPE)), // 获取JDBC类型
                resultSet.getString(JDBC_COL_TYPE_NAME), // 获取类型名称
                resultSet.getInt(JDBC_COL_COLUMN_SIZE), // 获取列大小
                resultSet.getInt(JDBC_COL_DECIMAL_DIGITS), // 获取小数位数
                getFullTableName(namespace, table) + " " + columnName, // 构建完整的列标识
                overrideDataType); // 传入覆盖的数据类型

        builder.addColumn(columnName, dataType); // 添加列名和数据类型到构建器
      }
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Getting a table metadata for the " // 错误消息
              + getFullTableName(namespace, table) // 完整表名
              + " table failed", // 错误消息
          e); // 异常对象
    }

    return builder.build(); // 构建并返回表元数据
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void importTable( // 导入表
      String namespace, // 命名空间名称
      String table, // 表名称
      Map<String, String> options, // 选项参数
      Map<String, DataType> overrideColumnsType) // 覆盖列类型的映射
      throws ExecutionException { // 可能抛出执行异常
    rdbEngine.throwIfImportNotSupported(); // 检查是否支持导入操作，如果不支持则抛出异常

    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      TableMetadata tableMetadata = getImportTableMetadata(namespace, table, overrideColumnsType); // 获取导入表的元数据

      createMetadataSchemaIfNotExists(connection); // 如果元数据schema不存在则创建

      createNamespacesTableIfNotExists(connection); // 如果命名空间表不存在则创建

      upsertIntoNamespacesTable(connection, namespace); // 插入或更新命名空间表

      addTableMetadata(connection, namespace, table, tableMetadata, true, false); // 添加表元数据
    } catch (SQLException | ExecutionException e) { // 捕获SQL异常或执行异常
      throw new ExecutionException( // 抛出执行异常
          String.format("Importing the %s table failed", getFullTableName(namespace, table)), e); // 格式化错误消息
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取命名空间中的表名集合
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      rdbEngine.setConnectionToReadOnly(connection, true); // 设置连接为只读模式

      // Get both regular and virtual table names
      // 获取普通表和虚拟表的表名
      Set<String> tableNames = new HashSet<>(); // 创建用于存储表名的集合

      tableNames.addAll(tableMetadataService.getNamespaceTableNames(connection, namespace)); // 添加普通表名到集合

      tableNames.addAll(virtualTableMetadataService.getNamespaceTableNames(connection, namespace)); // 添加虚拟表名到集合

      return tableNames; // 返回表名集合
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Getting the list of tables of the " + namespace + " schema failed", e); // 包含错误信息
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      rdbEngine.setConnectionToReadOnly(connection, true); // 设置连接为只读模式

      return namespaceMetadataService.namespaceExists(connection, namespace); // 返回命名空间是否存在
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException("Checking if the " + namespace + " schema exists failed", e); // 抛出执行异常
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void close() { // 关闭资源
    try { // 尝试关闭
      dataSource.close(); // 关闭数据库连接池
    } catch (SQLException e) { // 捕获SQL异常
      logger.warn("Failed to close the dataSource", e); // 记录警告日志
    }
  }

  /**
   * Get the vendor DB data type that is equivalent to the ScalarDB data type
   *
   * @param metadata a table metadata
   * @param columnName a column name
   * @return a vendor DB data type
   */
  private String getVendorDbColumnType(TableMetadata metadata, String columnName) { // 私有方法，获取与ScalarDB数据类型等价的数据库特定数据类型
    DataType scalarDbColumnType = metadata.getColumnDataType(columnName); // 获取ScalarDB列数据类型

    String dataType = rdbEngine.getDataTypeForEngine(scalarDbColumnType); // 获取数据库引擎对应的数据类型

    if (metadata.getPartitionKeyNames().contains(columnName) // 如果列是分区键
        || metadata.getClusteringKeyNames().contains(columnName)) { // 或者列是聚簇键
      String keyDataType = rdbEngine.getDataTypeForKey(scalarDbColumnType); // 获取键对应的数据类型

      return Optional.ofNullable(keyDataType).orElse(dataType); // 如果键数据类型不为null则返回，否则返回普通数据类型
    } else if (metadata.getSecondaryIndexNames().contains(columnName)) { // 如果列是二级索引
      String indexDataType = rdbEngine.getDataTypeForSecondaryIndex(scalarDbColumnType); // 获取二级索引对应的数据类型

      return Optional.ofNullable(indexDataType).orElse(dataType); // 如果索引数据类型不为null则返回，否则返回普通数据类型
    } else { // 否则是普通列
      return dataType; // 返回普通数据类型
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void createIndex( // 创建二级索引
      String namespace, // 命名空间名称
      String table, // 表名称
      String columnName, // 列名称
      Map<String, String> options) // 选项参数
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      VirtualTableInfo virtualTableInfo = // 获取虚拟表信息
          virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table); // 从虚拟表元数据服务中获取

      if (virtualTableInfo != null) { // 如果是虚拟表
        // For a virtual table
        // 对于虚拟表

        TableMetadata leftSourceTableMetadata = // 获取左源表元数据
            tableMetadataService.getTableMetadata( // 从表元数据服务中获取
                connection, // 数据库连接
                virtualTableInfo.getLeftSourceNamespaceName(), // 左源表命名空间
                virtualTableInfo.getLeftSourceTableName()); // 左源表名称

        if (leftSourceTableMetadata.getColumnNames().contains(columnName)) { // 如果列存在于左源表中
          // If the column exists in the left source table, create the index there
          // 如果列存在于左源表中，则在左源表上创建索引
          createIndexInternal( // 调用内部方法创建索引
              connection, // 数据库连接
              virtualTableInfo.getLeftSourceNamespaceName(), // 左源表命名空间
              virtualTableInfo.getLeftSourceTableName(), // 左源表名称
              columnName, // 列名
              leftSourceTableMetadata.getColumnDataType(columnName)); // 列数据类型
        }

        TableMetadata rightSourceTableMetadata = // 获取右源表元数据
            tableMetadataService.getTableMetadata( // 从表元数据服务中获取
                connection, // 数据库连接
                virtualTableInfo.getRightSourceNamespaceName(), // 右源表命名空间
                virtualTableInfo.getRightSourceTableName()); // 右源表名称

        if (rightSourceTableMetadata.getColumnNames().contains(columnName)) { // 如果列存在于右源表中
          // If the column exists in the right source table, create the index there
          // 如果列存在于右源表中，则在右源表上创建索引
          createIndexInternal( // 调用内部方法创建索引
              connection, // 数据库连接
              virtualTableInfo.getRightSourceNamespaceName(), // 右源表命名空间
              virtualTableInfo.getRightSourceTableName(), // 右源表名称
              columnName, // 列名
              rightSourceTableMetadata.getColumnDataType(columnName)); // 列数据类型
        }

        return; // 返回
      }

      // For a regular table
      // 对于普通表
      TableMetadata tableMetadata = // 获取表元数据
          tableMetadataService.getTableMetadata(connection, namespace, table); // 从表元数据服务中获取

      createIndexInternal( // 调用内部方法创建索引
          connection, namespace, table, columnName, tableMetadata.getColumnDataType(columnName)); // 传入连接、命名空间、表名、列名和数据类型
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化字符串
              "Creating the secondary index on the %s column for the %s table failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 列名和完整表名
          e); // 异常对象
    }
  }

  private void createIndexInternal( // 私有方法，内部创建索引
      Connection connection, // 数据库连接
      String namespace, // 命名空间名称
      String table, // 表名称
      String columnName, // 列名称
      DataType dataType) // 数据类型
      throws SQLException { // 可能抛出SQL异常
    alterToIndexColumnTypeIfNecessary(connection, namespace, table, columnName, dataType); // 如果需要，将列类型更改为索引兼容类型

    createIndex(connection, namespace, table, columnName, false); // 创建索引

    tableMetadataService.updateTableMetadata(connection, namespace, table, columnName, true); // 更新表元数据，标记列有索引
  }

  private void alterToIndexColumnTypeIfNecessary( // 私有方法，如果需要则将列类型更改为索引兼容类型
      Connection connection, // 数据库连接
      String namespace, // 命名空间名称
      String table, // 表名称
      String columnName, // 列名称
      DataType dataType) // 数据类型
      throws SQLException { // 可能抛出SQL异常
    String columnTypeForKey = rdbEngine.getDataTypeForSecondaryIndex(dataType); // 获取二级索引对应的列类型

    if (columnTypeForKey == null) { // 如果列类型为null
      // The column type does not need to be altered to be compatible with being secondary index
      // 列类型不需要更改为兼容二级索引的类型
      return; // 返回
    }

    String[] sqls = rdbEngine.alterColumnTypeSql(namespace, table, columnName, columnTypeForKey); // 获取更改列类型的SQL语句数组

    for (String sql : sqls) { // 遍历SQL语句
      execute(connection, sql); // 执行SQL语句
    }
  }

  private void alterToRegularColumnTypeIfNecessary( // 私有方法，如果需要则将列类型更改为普通列类型
      Connection connection, // 数据库连接
      String namespace, // 命名空间名称
      String table, // 表名称
      String columnName, // 列名称
      DataType dataType) // 数据类型
      throws SQLException { // 可能抛出SQL异常
    String columnTypeForKey = rdbEngine.getDataTypeForSecondaryIndex(dataType); // 获取二级索引对应的列类型

    if (columnTypeForKey == null) { // 如果列类型为null
      // The column type is already the type for a regular column. It was not altered to be
      // compatible with being a secondary index, so no alteration is necessary.
      // 列类型已经是普通列的类型。它没有被更改为兼容二级索引的类型，所以不需要更改。
      return; // 返回
    }

    String columnType = rdbEngine.getDataTypeForEngine(dataType); // 获取数据库引擎对应的列类型

    String[] sqls = rdbEngine.alterColumnTypeSql(namespace, table, columnName, columnType); // 获取更改列类型的SQL语句数组

    for (String sql : sqls) { // 遍历SQL语句
      execute(connection, sql); // 执行SQL语句
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void dropIndex(String namespace, String table, String columnName) // 删除二级索引
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      VirtualTableInfo virtualTableInfo = // 获取虚拟表信息
          virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table); // 从虚拟表元数据服务中获取

      if (virtualTableInfo != null) { // 如果是虚拟表
        // For a virtual table
        // 对于虚拟表

        TableMetadata leftSourceTableMetadata = // 获取左源表元数据
            tableMetadataService.getTableMetadata( // 从表元数据服务中获取
                connection, // 数据库连接
                virtualTableInfo.getLeftSourceNamespaceName(), // 左源表命名空间
                virtualTableInfo.getLeftSourceTableName()); // 左源表名称

        if (leftSourceTableMetadata.getColumnNames().contains(columnName)) { // 如果列存在于左源表中
          // If the column exists in the left source table, drop the index there
          // 如果列存在于左源表中，则在左源表上删除索引
          dropIndexInternal( // 调用内部方法删除索引
              connection, // 数据库连接
              virtualTableInfo.getLeftSourceNamespaceName(), // 左源表命名空间
              virtualTableInfo.getLeftSourceTableName(), // 左源表名称
              columnName, // 列名
              leftSourceTableMetadata.getColumnDataType(columnName)); // 列数据类型
        }

        TableMetadata rightSourceTableMetadata = // 获取右源表元数据
            tableMetadataService.getTableMetadata( // 从表元数据服务中获取
                connection, // 数据库连接
                virtualTableInfo.getRightSourceNamespaceName(), // 右源表命名空间
                virtualTableInfo.getRightSourceTableName()); // 右源表名称

        if (rightSourceTableMetadata.getColumnNames().contains(columnName)) { // 如果列存在于右源表中
          // If the column exists in the right source table, drop the index there
          // 如果列存在于右源表中，则在右源表上删除索引
          dropIndexInternal( // 调用内部方法删除索引
              connection, // 数据库连接
              virtualTableInfo.getRightSourceNamespaceName(), // 右源表命名空间
              virtualTableInfo.getRightSourceTableName(), // 右源表名称
              columnName, // 列名
              rightSourceTableMetadata.getColumnDataType(columnName)); // 列数据类型
        }

        return; // 返回
      }

      // For a regular table
      // 对于普通表
      TableMetadata tableMetadata = // 获取表元数据
          tableMetadataService.getTableMetadata(connection, namespace, table); // 从表元数据服务中获取

      dropIndexInternal( // 调用内部方法删除索引
          connection, namespace, table, columnName, tableMetadata.getColumnDataType(columnName)); // 传入连接、命名空间、表名、列名和数据类型
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化字符串
              "Dropping the secondary index on the %s column for the %s table failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 列名和完整表名
          e); // 异常对象
    }
  }

  private void dropIndexInternal( // 私有方法，内部删除索引
      Connection connection, // 数据库连接
      String namespace, // 命名空间名称
      String table, // 表名称
      String columnName, // 列名称
      DataType dataType) // 数据类型
      throws SQLException { // 可能抛出SQL异常
    dropIndex(connection, namespace, table, columnName); // 删除索引

    alterToRegularColumnTypeIfNecessary(connection, namespace, table, columnName, dataType); // 如果需要，将列类型更改为普通列类型

    tableMetadataService.updateTableMetadata(connection, namespace, table, columnName, false); // 更新表元数据，标记列没有索引
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间
      throws ExecutionException { // 可能抛出执行异常
    rdbEngine.throwIfInvalidNamespaceName(namespace); // 检查命名空间名称是否有效

    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      createSchemaIfNotExists(connection, namespace); // 如果schema不存在则创建

      createMetadataSchemaIfNotExists(connection); // 如果元数据schema不存在则创建

      createNamespacesTableIfNotExists(connection); // 如果命名空间表不存在则创建

      upsertIntoNamespacesTable(connection, namespace); // 插入或更新命名空间表
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException(String.format("Repairing the %s schema failed", namespace), e); // 抛出执行异常
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void repairTable( // 修复表
      String namespace, // 命名空间名称
      String table, // 表名称
      TableMetadata metadata, // 表元数据
      Map<String, String> options) // 选项参数
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      throwIfVirtualTableOrSourceTable(connection, namespace, table, "repairTable()"); // 检查是否是虚拟表或源表，如果是则抛出异常

      createMetadataSchemaIfNotExists(connection); // 如果元数据schema不存在则创建

      createTableInternal(connection, namespace, table, metadata, true); // 调用内部方法创建表，使用IF NOT EXISTS

      addTableMetadata(connection, namespace, table, metadata, true, true); // 添加表元数据，允许覆盖
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Repairing the " + getFullTableName(namespace, table) + " table failed ", e); // 包含错误信息
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void addNewColumnToTable( // 向表添加新列
      String namespace, // 命名空间名称
      String table, // 表名称
      String columnName, // 列名称
      DataType columnType) // 列数据类型
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      throwIfVirtualTableOrSourceTable(connection, namespace, table, "addNewColumnToTable()"); // 检查是否是虚拟表或源表，如果是则抛出异常

      TableMetadata currentTableMetadata = // 获取当前表元数据
          tableMetadataService.getTableMetadata(connection, namespace, table); // 从表元数据服务中获取

      TableMetadata updatedTableMetadata = // 构建更新后的表元数据
          TableMetadata.newBuilder(currentTableMetadata).addColumn(columnName, columnType).build(); // 添加新列到构建器并构建

      String addNewColumnStatement = // 构建ALTER TABLE ADD COLUMN语句
          "ALTER TABLE " // ALTER TABLE关键字
              + encloseFullTableName(namespace, table) // 完整的表名（带引号）
              + " ADD " // ADD关键字
              + enclose(columnName) // 列名（带引号）
              + " " // 空格
              + getVendorDbColumnType(updatedTableMetadata, columnName); // 获取数据库特定的列类型

      execute(connection, addNewColumnStatement); // 执行ALTER TABLE语句

      addTableMetadata(connection, namespace, table, updatedTableMetadata, false, true); // 更新表元数据
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化字符串
              "Adding the new %s column to the %s table failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 列名和完整表名
          e); // 异常对象
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表删除列
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      throwIfVirtualTableOrSourceTable(connection, namespace, table, "dropColumnFromTable()"); // 检查是否是虚拟表或源表，如果是则抛出异常

      TableMetadata currentTableMetadata = // 获取当前表元数据
          tableMetadataService.getTableMetadata(connection, namespace, table); // 从表元数据服务中获取

      TableMetadata updatedTableMetadata = // 构建更新后的表元数据
          TableMetadata.newBuilder(currentTableMetadata).removeColumn(columnName).build(); // 从构建器中移除列并构建

      String[] dropColumnStatements = rdbEngine.dropColumnSql(namespace, table, columnName); // 获取删除列的SQL语句数组

      for (String dropColumnStatement : dropColumnStatements) { // 遍历SQL语句
        execute(connection, dropColumnStatement); // 执行SQL语句
      }
      addTableMetadata(connection, namespace, table, updatedTableMetadata, false, true); // 更新表元数据
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化字符串
              "Dropping the %s column from the %s table failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 列名和完整表名
          e); // 异常对象
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void renameColumn( // 重命名列
      String namespace, // 命名空间名称
      String table, // 表名称
      String oldColumnName, // 旧列名
      String newColumnName) // 新列名
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      throwIfVirtualTableOrSourceTable(connection, namespace, table, "renameColumn()"); // 检查是否是虚拟表或源表，如果是则抛出异常

      TableMetadata currentTableMetadata = // 获取当前表元数据
          tableMetadataService.getTableMetadata(connection, namespace, table); // 从表元数据服务中获取

      assert currentTableMetadata != null; // 断言表元数据不为null

      rdbEngine.throwIfRenameColumnNotSupported(oldColumnName, currentTableMetadata); // 检查是否支持重命名该列

      TableMetadata.Builder tableMetadataBuilder = // 创建表元数据构建器
          TableMetadata.newBuilder(currentTableMetadata).renameColumn(oldColumnName, newColumnName); // 重命名列

      if (currentTableMetadata.getPartitionKeyNames().contains(oldColumnName)) { // 如果列是分区键
        tableMetadataBuilder.renamePartitionKey(oldColumnName, newColumnName); // 重命名分区键
      }
      if (currentTableMetadata.getClusteringKeyNames().contains(oldColumnName)) { // 如果列是聚簇键
        tableMetadataBuilder.renameClusteringKey(oldColumnName, newColumnName); // 重命名聚簇键
      }
      if (currentTableMetadata.getSecondaryIndexNames().contains(oldColumnName)) { // 如果列有二级索引
        tableMetadataBuilder.renameSecondaryIndex(oldColumnName, newColumnName); // 重命名二级索引
      }
      TableMetadata updatedTableMetadata = tableMetadataBuilder.build(); // 构建更新后的表元数据

      String renameColumnStatement = // 获取重命名列的SQL语句
          rdbEngine.renameColumnSql( // 调用数据库引擎生成SQL语句
              namespace, // 命名空间名称
              table, // 表名称
              oldColumnName, // 旧列名
              newColumnName, // 新列名
              getVendorDbColumnType(updatedTableMetadata, newColumnName)); // 获取新列的数据库特定类型

      execute(connection, renameColumnStatement); // 执行重命名列的SQL语句

      if (currentTableMetadata.getSecondaryIndexNames().contains(oldColumnName)) { // 如果列有二级索引
        String oldIndexName = getIndexName(namespace, table, oldColumnName); // 获取旧索引名

        String newIndexName = getIndexName(namespace, table, newColumnName); // 获取新索引名

        renameIndexInternal( // 调用内部方法重命名索引
            connection, namespace, table, newColumnName, oldIndexName, newIndexName); // 传入连接、命名空间、表名、新列名、旧索引名和新索引名
      }
      addTableMetadata(connection, namespace, table, updatedTableMetadata, false, true); // 更新表元数据
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化字符串
              "Renaming the %s column to %s in the %s table failed", // 错误消息模板
              oldColumnName, newColumnName, getFullTableName(namespace, table)), // 旧列名、新列名和完整表名
          e); // 异常对象
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void alterColumnType( // 更改列类型
      String namespace, // 命名空间名称
      String table, // 表名称
      String columnName, // 列名称
      DataType newColumnType) // 新的数据类型
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      throwIfVirtualTableOrSourceTable(connection, namespace, table, "alterColumnType()"); // 检查是否是虚拟表或源表，如果是则抛出异常

      TableMetadata currentTableMetadata = // 获取当前表元数据
          tableMetadataService.getTableMetadata(connection, namespace, table); // 从表元数据服务中获取

      assert currentTableMetadata != null; // 断言表元数据不为null

      DataType currentColumnType = currentTableMetadata.getColumnDataType(columnName); // 获取当前列的数据类型

      rdbEngine.throwIfAlterColumnTypeNotSupported(currentColumnType, newColumnType); // 检查是否支持更改列类型

      TableMetadata updatedTableMetadata = // 构建更新后的表元数据
          TableMetadata.newBuilder(currentTableMetadata) // 创建构建器
              .removeColumn(columnName) // 移除列
              .addColumn(columnName, newColumnType) // 添加列（使用新类型）
              .build(); // 构建

      String newStorageColumnType = getVendorDbColumnType(updatedTableMetadata, columnName); // 获取新的数据库特定列类型

      String[] alterColumnTypeStatements = // 获取更改列类型的SQL语句数组
          rdbEngine.alterColumnTypeSql(namespace, table, columnName, newStorageColumnType); // 调用数据库引擎生成SQL语句

      for (String alterColumnTypeStatement : alterColumnTypeStatements) { // 遍历SQL语句
        execute(connection, alterColumnTypeStatement); // 执行SQL语句
      }
      addTableMetadata(connection, namespace, table, updatedTableMetadata, false, true); // 更新表元数据
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化字符串
              "Altering the %s column type to %s in the %s table failed", // 错误消息模板
              columnName, newColumnType, getFullTableName(namespace, table)), // 列名、新类型和完整表名
          e); // 异常对象
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表
      throws ExecutionException { // 可能抛出执行异常
    rdbEngine.throwIfInvalidTableName(newTableName); // 检查新表名是否有效

    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      throwIfVirtualTableOrSourceTable(connection, namespace, oldTableName, "renameTable()"); // 检查是否是虚拟表或源表，如果是则抛出异常

      TableMetadata tableMetadata = // 获取表元数据
          tableMetadataService.getTableMetadata(connection, namespace, oldTableName); // 从表元数据服务中获取

      assert tableMetadata != null; // 断言表元数据不为null

      String renameTableStatement = rdbEngine.renameTableSql(namespace, oldTableName, newTableName); // 获取重命名表的SQL语句

      execute(connection, renameTableStatement); // 执行重命名表的SQL语句

      tableMetadataService.deleteTableMetadata(connection, namespace, oldTableName, false); // 删除旧表的元数据

      for (String indexedColumnName : tableMetadata.getSecondaryIndexNames()) { // 遍历所有有索引的列
        String oldIndexName = getIndexName(namespace, oldTableName, indexedColumnName); // 获取旧索引名

        String newIndexName = getIndexName(namespace, newTableName, indexedColumnName); // 获取新索引名

        renameIndexInternal( // 调用内部方法重命名索引
            connection, namespace, newTableName, indexedColumnName, oldIndexName, newIndexName); // 传入连接、命名空间、新表名、列名、旧索引名和新索引名
      }
      addTableMetadata(connection, namespace, newTableName, tableMetadata, false, false); // 添加新表的元数据
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化字符串
              "Renaming the %s table to %s failed", // 错误消息模板
              getFullTableName(namespace, oldTableName), getFullTableName(namespace, newTableName)), // 旧表名和新表名
          e); // 异常对象
    }
  }

  private void renameIndexInternal( // 私有方法，内部重命名索引
      Connection connection, // 数据库连接
      String schema, // schema名称
      String table, // 表名称
      String column, // 列名称
      String oldIndexName, // 旧索引名
      String newIndexName) // 新索引名
      throws SQLException { // 可能抛出SQL异常
    String[] sqls = rdbEngine.renameIndexSqls(schema, table, column, oldIndexName, newIndexName); // 获取重命名索引的SQL语句数组

    for (String sql : sqls) { // 遍历SQL语句
      execute(connection, sql); // 执行SQL语句
    }
  }

  @VisibleForTesting // 标记为测试可见的方法
  void createIndex( // 创建索引
      Connection connection, // 数据库连接
      String schema, // schema名称
      String table, // 表名称
      String indexedColumn, // 索引列名称
      boolean ifNotExists) // 是否使用IF NOT EXISTS语法
      throws SQLException { // 可能抛出SQL异常
    String indexName = getIndexName(schema, table, indexedColumn); // 获取索引名

    String createIndexStatement = rdbEngine.createIndexSql(schema, table, indexName, indexedColumn); // 获取创建索引的SQL语句

    if (ifNotExists) { // 如果使用IF NOT EXISTS语法
      createIndexStatement = rdbEngine.tryAddIfNotExistsToCreateIndexSql(createIndexStatement); // 尝试添加IF NOT EXISTS子句
    }
    try { // 尝试执行SQL语句
      execute( // 执行SQL语句
          connection, // 数据库连接
          createIndexStatement, // SQL语句
          ifNotExists ? null : rdbEngine::throwIfDuplicatedIndexWarning); // 如果不是IF NOT EXISTS模式则处理重复索引警告
    } catch (SQLException e) { // 捕获SQL异常
      // Suppress the exception thrown when the index already exists
      // 抑制索引已存在时抛出的异常
      if (!(ifNotExists && rdbEngine.isDuplicateIndexError(e))) { // 如果不是IF NOT EXISTS模式或者不是重复索引错误
        throw e; // 重新抛出异常
      }
    }
  }

  private void dropIndex(Connection connection, String schema, String table, String indexedColumn) // 私有方法，删除索引
      throws SQLException { // 可能抛出SQL异常
    String indexName = getIndexName(schema, table, indexedColumn); // 获取索引名

    String sql = rdbEngine.dropIndexSql(schema, table, indexName); // 获取删除索引的SQL语句

    execute(connection, sql); // 执行SQL语句
  }

  private String getIndexName(String schema, String table, String indexedColumn) { // 私有方法，生成索引名
    return String.join("_", INDEX_NAME_PREFIX, schema, table, indexedColumn); // 使用下划线连接索引前缀、schema名、表名和列名
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      rdbEngine.setConnectionToReadOnly(connection, true); // 设置连接为只读模式

      return namespaceMetadataService.getNamespaceNames(connection); // 返回命名空间名称集合
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException("Getting the existing schema names failed", e); // 抛出执行异常
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级ScalarDB环境
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      Set<String> namespaceNamesOfExistingTables = new HashSet<>(); // 创建用于存储现有表命名空间的集合

      // Get namespaces of existing tables (both regular and virtual tables)
      // 获取现有表的命名空间（包括普通表和虚拟表）
      namespaceNamesOfExistingTables.addAll( // 添加普通表的命名空间
          tableMetadataService.getNamespaceNamesOfExistingTables(connection)); // 从表元数据服务中获取

      namespaceNamesOfExistingTables.addAll( // 添加虚拟表的命名空间
          virtualTableMetadataService.getNamespaceNamesOfExistingTables(connection)); // 从虚拟表元数据服务中获取

      if (namespaceNamesOfExistingTables.isEmpty()) { // 如果没有现有表
        // No existing tables, so no need to upgrade
        // 没有现有表，所以不需要升级
        return; // 返回
      }

      createMetadataSchemaIfNotExists(connection); // 如果元数据schema不存在则创建

      createNamespacesTableIfNotExists(connection); // 如果命名空间表不存在则创建

      for (String namespace : namespaceNamesOfExistingTables) { // 遍历所有命名空间
        upsertIntoNamespacesTable(connection, namespace); // 插入或更新命名空间表
      }
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException("Upgrading the ScalarDB environment failed", e); // 抛出执行异常
    }
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public StorageInfo getStorageInfo(String namespace) throws ExecutionException { // 获取存储信息
    boolean consistentVirtualTableReadGuaranteed; // 标记是否保证虚拟表读一致性

    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      int isolationLevel = connection.getTransactionIsolation(); // 获取事务隔离级别

      consistentVirtualTableReadGuaranteed = // 判断是否保证虚拟表读一致性
          isolationLevel >= rdbEngine.getMinimumIsolationLevelForConsistentVirtualTableRead(); // 检查隔离级别是否达到最低要求
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException("Getting the transaction isolation level failed", e); // 抛出执行异常
    }

    return new StorageInfoImpl( // 返回存储信息实现对象
        "jdbc", // 存储类型为jdbc
        StorageInfo.MutationAtomicityUnit.STORAGE, // 变更原子性单位为存储级别
        // No limit on the number of mutations
        // 对变更数量没有限制
        Integer.MAX_VALUE, // 设置最大变更数为Integer.MAX_VALUE
        consistentVirtualTableReadGuaranteed); // 设置是否保证虚拟表读一致性
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public void createVirtualTable( // 创建虚拟表
      String namespace, // 命名空间名称
      String table, // 表名称
      String leftSourceNamespace, // 左源表命名空间
      String leftSourceTable, // 左源表名称
      String rightSourceNamespace, // 右源表命名空间
      String rightSourceTable, // 右源表名称
      VirtualTableJoinType joinType, // 连接类型
      Map<String, String> options) // 选项参数
      throws ExecutionException { // 可能抛出执行异常
    rdbEngine.throwIfInvalidTableName(table); // 检查表名是否有效

    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      // Create View
      // 创建视图
      createVirtualTableView( // 调用内部方法创建虚拟表视图
          connection, // 数据库连接
          namespace, // 命名空间名称
          table, // 表名称
          leftSourceNamespace, // 左源表命名空间
          leftSourceTable, // 左源表名称
          rightSourceNamespace, // 右源表命名空间
          rightSourceTable, // 右源表名称
          joinType); // 连接类型

      // Add metadata
      // 添加元数据
      createMetadataSchemaIfNotExists(connection); // 如果元数据schema不存在则创建

      virtualTableMetadataService.createVirtualTablesTableIfNotExists(connection); // 如果虚拟表元数据表不存在则创建

      virtualTableMetadataService.insertIntoVirtualTablesTable( // 插入虚拟表元数据
          connection, // 数据库连接
          namespace, // 命名空间名称
          table, // 表名称
          leftSourceNamespace, // 左源表命名空间
          leftSourceTable, // 左源表名称
          rightSourceNamespace, // 右源表命名空间
          rightSourceTable, // 右源表名称
          joinType, // 连接类型
          ""); // 空的描述字符串
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Creating the virtual table " // 错误消息
              + getFullTableName(namespace, table) // 完整的虚拟表名
              + " from source tables " // 错误消息
              + getFullTableName(leftSourceNamespace, leftSourceTable) // 左源表完整名称
              + " and " // 错误消息
              + getFullTableName(rightSourceNamespace, rightSourceTable) // 右源表完整名称
              + " failed", // 错误消息
          e); // 异常对象
    }
  }

  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE") // 抑制FindBugs关于将非常量字符串传递给execute的警告
  private void createVirtualTableView( // 私有方法，创建虚拟表视图
      Connection connection, // 数据库连接
      String namespace, // 命名空间名称
      String table, // 表名称
      String leftSourceNamespace, // 左源表命名空间
      String leftSourceTable, // 左源表名称
      String rightSourceNamespace, // 右源表命名空间
      String rightSourceTable, // 右源表名称
      VirtualTableJoinType joinType) // 连接类型
      throws SQLException { // 可能抛出SQL异常
    TableMetadata leftSourceTableMetadata = // 获取左源表元数据
        tableMetadataService.getTableMetadata(connection, leftSourceNamespace, leftSourceTable); // 从表元数据服务中获取

    TableMetadata rightSourceTableMetadata = // 获取右源表元数据
        tableMetadataService.getTableMetadata(connection, rightSourceNamespace, rightSourceTable); // 从表元数据服务中获取

    assert leftSourceTableMetadata != null && rightSourceTableMetadata != null; // 断言两个源表元数据都不为null

    StringBuilder createViewSql = new StringBuilder("CREATE VIEW "); // 创建字符串构建器，开始构建CREATE VIEW语句

    createViewSql.append(encloseFullTableName(namespace, table)); // 追加完整的视图名（带引号）

    createViewSql.append(" AS SELECT "); // 追加AS SELECT子句

    // Add primary key columns from the left source table
    // 添加左源表的主键列
    for (String pkColumn : leftSourceTableMetadata.getPartitionKeyNames()) { // 遍历左源表的分区键
      createViewSql.append("t1.").append(enclose(pkColumn)); // 追加t1.列名（带引号）

      createViewSql.append(" AS ").append(enclose(pkColumn)).append(", "); // 追加AS 列名（带引号）和逗号
    }
    for (String pkColumn : leftSourceTableMetadata.getClusteringKeyNames()) { // 遍历左源表的聚簇键
      createViewSql.append("t1.").append(enclose(pkColumn)); // 追加t1.列名（带引号）

      createViewSql.append(" AS ").append(enclose(pkColumn)).append(", "); // 追加AS 列名（带引号）和逗号
    }

    // Get primary key columns (same for both tables)
    // 获取主键列（两个表相同）
    Set<String> primaryKeyColumns = // 创建主键列集合
        Sets.newHashSet( // 创建哈希集合
            Iterables.concat( // 连接两个可迭代对象
                leftSourceTableMetadata.getPartitionKeyNames(), // 分区键名称
                leftSourceTableMetadata.getClusteringKeyNames())); // 聚簇键名称

    // Add non-primary key columns from the left source table
    // 添加左源表的非主键列
    for (String column : leftSourceTableMetadata.getColumnNames()) { // 遍历左源表的所有列名
      if (!primaryKeyColumns.contains(column)) { // 如果列不是主键列
        createViewSql.append("t1.").append(enclose(column)); // 追加t1.列名（带引号）

        createViewSql.append(" AS ").append(enclose(column)).append(", "); // 追加AS 列名（带引号）和逗号
      }
    }

    // Add non-primary key columns from the right source table
    // 添加右源表的非主键列
    for (String column : rightSourceTableMetadata.getColumnNames()) { // 遍历右源表的所有列名
      if (!primaryKeyColumns.contains(column)) { // 如果列不是主键列
        createViewSql.append("t2.").append(enclose(column)); // 追加t2.列名（带引号）

        createViewSql.append(" AS ").append(enclose(column)).append(", "); // 追加AS 列名（带引号）和逗号
      }
    }

    // Remove trailing comma and space
    // 移除末尾的逗号和空格
    createViewSql.setLength(createViewSql.length() - 2); // 设置字符串长度，去掉最后两个字符

    // Add FROM clause
    // 添加FROM子句
    createViewSql.append(" FROM "); // 追加FROM关键字

    createViewSql.append(encloseFullTableName(leftSourceNamespace, leftSourceTable)); // 追加左源表完整名称（带引号）

    createViewSql.append(" t1 "); // 追加t1别名

    // Add JOIN type based on joinType parameter
    // 根据joinType参数添加JOIN类型
    switch (joinType) { // 切换连接类型
      case INNER: // 内连接
        createViewSql.append("INNER JOIN "); // 追加INNER JOIN
        break; // 跳出switch
      case LEFT_OUTER: // 左外连接
        createViewSql.append("LEFT OUTER JOIN "); // 追加LEFT OUTER JOIN
        break; // 跳出switch
      default: // 默认情况
        throw new AssertionError("Unexpected join type: " + joinType); // 抛出断言错误
    }

    createViewSql.append(encloseFullTableName(rightSourceNamespace, rightSourceTable)); // 追加右源表完整名称（带引号）

    createViewSql.append(" t2 ON "); // 追加t2别名和ON关键字

    // Add JOIN conditions for partition keys
    // 添加分区键的连接条件
    boolean firstCondition = true; // 标记是否是第一个条件

    for (String pkColumn : leftSourceTableMetadata.getPartitionKeyNames()) { // 遍历左源表的分区键
      if (!firstCondition) { // 如果不是第一个条件
        createViewSql.append(" AND "); // 追加AND关键字
      }
      createViewSql.append("t1.").append(enclose(pkColumn)); // 追加t1.列名（带引号）

      createViewSql.append(" = "); // 追加等号

      createViewSql.append("t2.").append(enclose(pkColumn)); // 追加t2.列名（带引号）

      firstCondition = false; // 设置第一个条件标记为false
    }

    // Add JOIN conditions for clustering keys
    // 添加聚簇键的连接条件
    for (String ckColumn : leftSourceTableMetadata.getClusteringKeyNames()) { // 遍历左源表的聚簇键
      if (!firstCondition) { // 如果不是第一个条件
        createViewSql.append(" AND "); // 追加AND关键字
      }
      createViewSql.append("t1.").append(enclose(ckColumn)); // 追加t1.列名（带引号）

      createViewSql.append(" = "); // 追加等号

      createViewSql.append("t2.").append(enclose(ckColumn)); // 追加t2.列名（带引号）

      firstCondition = false; // 设置第一个条件标记为false
    }

    execute(connection, createViewSql.toString()); // 执行CREATE VIEW语句
  }

  private void dropVirtualTableView(Connection connection, String namespace, String table) // 私有方法，删除虚拟表视图
      throws SQLException { // 可能抛出SQL异常
    String dropViewStatement = "DROP VIEW " + encloseFullTableName(namespace, table); // 构建DROP VIEW语句

    execute(connection, dropViewStatement); // 执行DROP VIEW语句
  }

  @Override // 重写DistributedStorageAdmin接口的方法
  public Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table) // 获取虚拟表信息
      throws ExecutionException { // 可能抛出执行异常
    try (Connection connection = dataSource.getConnection()) { // 获取数据库连接
      rdbEngine.setConnectionToReadOnly(connection, true); // 设置连接为只读模式

      return Optional.ofNullable( // 返回Optional包装的虚拟表信息
          virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table)); // 从虚拟表元数据服务中获取
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException( // 抛出执行异常
          "Getting virtual table info for the " // 错误消息
              + getFullTableName(namespace, table) // 完整表名
              + " table failed", // 错误消息
          e); // 异常对象
    }
  }

  private void throwIfVirtualTableOrSourceTable( // 私有方法，如果是虚拟表或源表则抛出异常
      Connection connection, // 数据库连接
      String namespace, // 命名空间名称
      String table, // 表名称
      String method) // 方法名称
      throws SQLException { // 可能抛出SQL异常
    VirtualTableInfo virtualTableInfo = // 获取虚拟表信息
        virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table); // 从虚拟表元数据服务中获取

    if (virtualTableInfo != null) { // 如果是虚拟表
      throw new UnsupportedOperationException( // 抛出不支持操作异常
          "Currently, " + method + " is not supported for virtual tables and their source tables"); // 错误消息
    }

    List<VirtualTableInfo> virtualTableInfos = // 获取以该表为源表的所有虚拟表信息
        virtualTableMetadataService.getVirtualTableInfosBySourceTable(connection, namespace, table); // 从虚拟表元数据服务中获取

    if (!virtualTableInfos.isEmpty()) { // 如果存在以该表为源表的虚拟表
      throw new UnsupportedOperationException( // 抛出不支持操作异常
          "Currently, " + method + " is not supported for virtual tables and their source tables"); // 错误消息
    }
  }

  @VisibleForTesting // 标记为测试可见的方法
  void addTableMetadata( // 添加表元数据
      Connection connection, // 数据库连接
      String namespace, // 命名空间名称
      String table, // 表名称
      TableMetadata metadata, // 表元数据
      boolean createMetadataTable, // 是否创建元数据表
      boolean overwriteMetadata) // 是否覆盖元数据
      throws SQLException { // 可能抛出SQL异常
    tableMetadataService.addTableMetadata( // 调用表元数据服务添加元数据
        connection, namespace, table, metadata, createMetadataTable, overwriteMetadata); // 传入所有参数
  }

  @VisibleForTesting // 标记为测试可见的方法
  void createTableMetadataTableIfNotExists(Connection connection) throws SQLException { // 如果表元数据表不存在则创建
    tableMetadataService.createTableMetadataTableIfNotExists(connection); // 调用表元数据服务创建表
  }

  @VisibleForTesting // 标记为测试可见的方法
  void createNamespacesTableIfNotExists(Connection connection) throws SQLException { // 如果命名空间表不存在则创建
    namespaceMetadataService.createNamespacesTableIfNotExists(connection); // 调用命名空间元数据服务创建表
  }

  @VisibleForTesting // 标记为测试可见的方法
  void upsertIntoNamespacesTable(Connection connection, String namespace) throws SQLException { // 插入或更新命名空间表
    namespaceMetadataService.upsertIntoNamespacesTable(connection, namespace); // 调用命名空间元数据服务执行upsert操作
  }

  @VisibleForTesting // 标记为测试可见的方法
  void createMetadataSchemaIfNotExists(Connection connection) throws SQLException { // 如果元数据schema不存在则创建
    createSchemaIfNotExists(connection, metadataSchema); // 调用内部方法创建schema
  }

  private void deleteMetadataSchemaIfEmpty(Connection connection) throws SQLException { // 私有方法，如果元数据schema为空则删除
    Set<String> internalTableNames = getInternalTableNames(connection, metadataSchema); // 获取元数据schema中的内部表名

    if (!internalTableNames.isEmpty()) { // 如果还有内部表
      return; // 返回，不删除
    }

    String sql = rdbEngine.deleteMetadataSchemaSql(metadataSchema); // 获取删除元数据schema的SQL语句

    execute(connection, sql); // 执行SQL语句
  }

  private void createTable(Connection connection, String createTableStatement, boolean ifNotExists) // 私有方法，创建表
      throws SQLException { // 可能抛出SQL异常
    String stmt = createTableStatement; // 保存CREATE TABLE语句

    if (ifNotExists) { // 如果使用IF NOT EXISTS语法
      stmt = rdbEngine.tryAddIfNotExistsToCreateTableSql(createTableStatement); // 尝试添加IF NOT EXISTS子句
    }
    try { // 尝试执行SQL语句
      execute(connection, stmt); // 执行SQL语句
    } catch (SQLException e) { // 捕获SQL异常
      // Suppress the exception thrown when the table already exists
      // 抑制表已存在时抛出的异常
      if (!(ifNotExists && rdbEngine.isDuplicateTableError(e))) { // 如果不是IF NOT EXISTS模式或者不是重复表错误
        throw e; // 重新抛出异常
      }
    }
  }

  private boolean internalTableExists(Connection connection, String namespace, String table) // 私有方法，检查内部表是否存在
      throws ExecutionException { // 可能抛出执行异常
    String fullTableName = encloseFullTableName(namespace, table); // 获取完整的表名（带引号）

    String sql = rdbEngine.internalTableExistsCheckSql(fullTableName); // 获取检查表是否存在的SQL语句

    try { // 尝试执行SQL语句
      execute(connection, sql); // 执行SQL语句

      return true; // 返回true（表存在）
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the table does not exist when executing the select
      // query
      // 如果表不存在，执行select查询时会抛出异常
      if (rdbEngine.isUndefinedTableError(e)) { // 如果是表未定义错误
        return false; // 返回false（表不存在）
      }
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化字符串
              "Checking if the %s table exists failed", getFullTableName(namespace, table)), // 错误消息
          e); // 异常对象
    }
  }

  private void createSchemaIfNotExists(Connection connection, String schema) throws SQLException { // 私有方法，如果schema不存在则创建
    String[] sqls = rdbEngine.createSchemaIfNotExistsSqls(schema); // 获取创建schema的SQL语句数组

    try { // 尝试执行SQL语句
      execute(connection, sqls); // 执行SQL语句
    } catch (SQLException e) { // 捕获SQL异常
      // Suppress exceptions indicating the duplicate metadata schema
      // 抑制表示元数据schema重复的异常
      if (!rdbEngine.isCreateMetadataSchemaDuplicateSchemaError(e)) { // 如果不是元数据schema重复错误
        throw e; // 重新抛出异常
      }
    }
  }

  private String enclose(String name) { // 私有方法，给名称添加引号
    return rdbEngine.enclose(name); // 调用数据库引擎的enclose方法
  }

  private String encloseFullTableName(String schema, String table) { // 私有方法，给完整表名添加引号
    return rdbEngine.encloseFullTableName(schema, table); // 调用数据库引擎的encloseFullTableName方法
  }

  static void execute(Connection connection, String sql) throws SQLException { // 静态方法，执行SQL语句
    execute(connection, sql, null); // 调用重载方法，不处理警告
  }

  static void execute(Connection connection, String sql, @Nullable SqlWarningHandler handler) // 静态方法，执行SQL语句并处理警告
      throws SQLException { // 可能抛出SQL异常
    if (Strings.isNullOrEmpty(sql)) { // 如果SQL语句为空
      return; // 返回，不执行
    }
    try (Statement stmt = connection.createStatement()) { // 创建Statement对象
      stmt.execute(sql); // 执行SQL语句

      throwSqlWarningIfNeeded(handler, stmt); // 如果需要则抛出SQL警告
    }
  }

  private static void throwSqlWarningIfNeeded(SqlWarningHandler handler, Statement stmt) // 私有静态方法，如果需要则抛出SQL警告
      throws SQLException { // 可能抛出SQL异常
    if (handler == null) { // 如果警告处理器为null
      return; // 返回，不处理警告
    }
    SQLWarning warning = stmt.getWarnings(); // 获取SQL警告

    while (warning != null) { // 遍历所有警告
      handler.throwSqlWarningIfNeeded(warning); // 调用警告处理器处理警告

      warning = warning.getNextWarning(); // 获取下一个警告
    }
  }

  static void execute(Connection connection, String[] sqls) throws SQLException { // 静态方法，执行SQL语句数组
    execute(connection, sqls, null); // 调用重载方法，不处理警告
  }

  static void execute( // 静态方法，执行SQL语句数组并处理警告
      Connection connection, // 数据库连接
      String[] sqls, // SQL语句数组
      @Nullable SqlWarningHandler warningHandler) // 警告处理器
      throws SQLException { // 可能抛出SQL异常
    for (String sql : sqls) { // 遍历SQL语句数组
      execute(connection, sql, warningHandler); // 执行每条SQL语句
    }
  }

  @FunctionalInterface // 标记为函数式接口
  interface SqlWarningHandler { // SQL警告处理器接口
    void throwSqlWarningIfNeeded(SQLWarning warning) throws SQLException; // 如果需要则抛出SQL警告的方法
  }
}