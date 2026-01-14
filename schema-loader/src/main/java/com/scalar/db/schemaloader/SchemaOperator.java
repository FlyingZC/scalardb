package com.scalar.db.schemaloader; // 包声明，定义该类所在的包路径

import com.google.common.annotations.VisibleForTesting; // 导入Google Guava的可见性测试注解
import com.google.common.base.Suppliers; // 导入Google Guava的Supplier工具类，用于延迟初始化
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口
import com.scalar.db.api.DistributedTransactionAdmin; // 导入分布式事务管理接口
import com.scalar.db.api.TableMetadata; // 导入表元数据接口
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.schemaloader.alteration.TableMetadataAlteration; // 导入表元数据变更类
import com.scalar.db.schemaloader.alteration.TableMetadataAlterationProcessor; // 导入表元数据变更处理器
import com.scalar.db.service.StorageFactory; // 导入存储工厂类
import com.scalar.db.service.TransactionFactory; // 导入事务工厂类
import com.scalar.db.util.ScalarDbUtils; // 导入ScalarDB工具类
import java.io.IOException; // 导入IO异常类
import java.nio.file.Path; // 导入文件路径类
import java.util.HashMap; // 导入HashMap集合类
import java.util.HashSet; // 导入HashSet集合类
import java.util.List; // 导入List接口
import java.util.Map; // 导入Map接口
import java.util.Properties; // 导入Properties配置类
import java.util.Set; // 导入Set接口
import java.util.concurrent.atomic.AtomicBoolean; // 导入原子布尔类，用于线程安全的布尔值
import java.util.function.Supplier; // 导入Supplier函数式接口
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类

@ThreadSafe // 标记该类为线程安全的，允许多线程并发访问
public class SchemaOperator implements AutoCloseable { // SchemaOperator类，负责数据库模式操作的核心类，实现了AutoCloseable接口以支持资源自动关闭
  private static final Logger logger = LoggerFactory.getLogger(SchemaOperator.class); // 日志记录器，用于记录操作日志和错误信息

  private final Supplier<DistributedStorageAdmin> storageAdmin; // 分布式存储管理器的延迟加载Supplier，用于按需创建存储管理器实例
  private final AtomicBoolean storageAdminLoaded = new AtomicBoolean(); // 原子布尔值，标记存储管理器是否已加载，用于线程安全的状态跟踪
  private final Supplier<DistributedTransactionAdmin> transactionAdmin; // 分布式事务管理器的延迟加载Supplier，用于按需创建事务管理器实例
  private final AtomicBoolean transactionAdminLoaded = new AtomicBoolean(); // 原子布尔值，标记事务管理器是否已加载，用于线程安全的状态跟踪
  private final TableMetadataAlterationProcessor alterationProcessor; // 表元数据变更处理器，负责计算和执行表结构的变更操作

  public SchemaOperator(Path propertiesFilePath) throws IOException { // 构造函数，接收属性文件路径作为参数，用于初始化SchemaOperator实例
    this(StorageFactory.create(propertiesFilePath), TransactionFactory.create(propertiesFilePath)); // 调用另一个构造函数，通过属性文件路径创建存储工厂和事务工厂
  }

  public SchemaOperator(Properties properties) { // 构造函数，接收Properties对象作为参数，用于初始化SchemaOperator实例
    this(StorageFactory.create(properties), TransactionFactory.create(properties)); // 调用另一个构造函数，通过Properties对象创建存储工厂和事务工厂
  }

  @VisibleForTesting // 标记该构造函数为测试可见，仅用于测试目的
  SchemaOperator(StorageFactory storageFactory, TransactionFactory transactionFactory) { // 构造函数，接收存储工厂和事务工厂作为参数，用于测试场景
    storageAdmin = // 初始化存储管理器Supplier，使用延迟加载模式
        Suppliers.memoize( // 使用Guava的memoize方法实现延迟加载和缓存
            () -> { // Lambda表达式，定义Supplier的get方法实现
              storageAdminLoaded.set(true); // 设置存储管理器已加载标志为true
              return storageFactory.getStorageAdmin(); // 从存储工厂获取存储管理器实例
            });
    transactionAdmin = // 初始化事务管理器Supplier，使用延迟加载模式
        Suppliers.memoize( // 使用Guava的memoize方法实现延迟加载和缓存
            () -> { // Lambda表达式，定义Supplier的get方法实现
              transactionAdminLoaded.set(true); // 设置事务管理器已加载标志为true
              return transactionFactory.getTransactionAdmin(); // 从事务工厂获取事务管理器实例
            });
    alterationProcessor = new TableMetadataAlterationProcessor(); // 创建表元数据变更处理器实例
  }

  @VisibleForTesting // 标记该构造函数为测试可见，仅用于测试目的
  SchemaOperator( // 构造函数，接收存储管理器、事务管理器和变更处理器作为参数，用于测试场景
      DistributedStorageAdmin storageAdmin, // 分布式存储管理器参数
      DistributedTransactionAdmin transactionAdmin, // 分布式事务管理器参数
      TableMetadataAlterationProcessor alterationProcessor) { // 表元数据变更处理器参数
    this.storageAdmin = () -> storageAdmin; // 直接使用传入的存储管理器创建Supplier，不使用延迟加载
    storageAdminLoaded.set(true); // 设置存储管理器已加载标志为true
    this.transactionAdmin = () -> transactionAdmin; // 直接使用传入的事务管理器创建Supplier，不使用延迟加载
    transactionAdminLoaded.set(true); // 设置事务管理器已加载标志为true
    this.alterationProcessor = alterationProcessor; // 直接使用传入的变更处理器
  }

  public void createTables(List<TableSchema> tableSchemaList) throws SchemaLoaderException { // 创建表的方法，接收表模式列表作为参数，批量创建数据库表
    for (TableSchema tableSchema : tableSchemaList) { // 遍历表模式列表，逐个处理每个表
      String namespace = tableSchema.getNamespace(); // 获取表的命名空间名称
      String tableName = tableSchema.getTable(); // 获取表的名称

      createNamespace(namespace, tableSchema.getOptions()); // 创建命名空间，使用表模式中的配置选项
      if (tableExists(namespace, tableName, tableSchema.isTransactionTable())) { // 检查表是否已存在，根据是否为事务表选择对应的检查方法
        logger.warn("Table {} in the namespace {} already exists", tableName, namespace); // 如果表已存在，记录警告日志
      } else { // 如果表不存在
        createTable(tableSchema); // 创建表
      }
    }
  }

  public void repairNamespaces(List<TableSchema> tableSchemaList) throws SchemaLoaderException { // 修复命名空间的方法，用于修复损坏或不一致的命名空间配置
    // 为每个命名空间任意选择一个表的配置进行修复，选择规则如下：
    // - 如果命名空间只包含事务表，使用第一个列出的表的配置
    // - 如果命名空间包含事务表和存储表，使用第一个列出的事务表的配置
    // - 如果命名空间只包含存储表，使用第一个列出的表的配置
    //
    // 这意味着如果同一个命名空间中的表有不同的配置选项（如资源单元、复制因子等），
    // 只有被选中表的选项会被用于修复操作
    Map<String, TableSchema> namespaceToSelectedTableSchema = new HashMap<>(); // 创建映射，用于存储命名空间到选中表模式的映射关系
    for (TableSchema table : tableSchemaList) { // 遍历表模式列表
      TableSchema selectedTable = namespaceToSelectedTableSchema.get(table.getNamespace()); // 获取当前命名空间已选中的表模式

      if (selectedTable != null // 如果已存在选中的表，并且当前表是事务表而选中表不是事务表
          && !selectedTable.isTransactionTable() // 检查选中表是否不是事务表
          && table.isTransactionTable()) { // 检查当前表是否是事务表
        // 命名空间包含存储表和事务表的情况
        // 用第一个列出的事务表替换选中的"存储"表
        namespaceToSelectedTableSchema.put(table.getNamespace(), table); // 用事务表替换选中表
      } else { // 如果不存在选中表，或者当前表不是事务表
        namespaceToSelectedTableSchema.putIfAbsent(table.getNamespace(), table); // 如果命名空间不存在选中表，则添加当前表
      }
    }
    for (TableSchema tableSchema : namespaceToSelectedTableSchema.values()) { // 遍历所有选中的表模式
      try { // 开始异常捕获
        if (tableSchema.isTransactionTable()) { // 如果是事务表
          transactionAdmin // 调用事务管理器
              .get() // 获取事务管理器实例
              .repairNamespace(tableSchema.getNamespace(), tableSchema.getOptions()); // 修复事务命名空间
        } else { // 如果是存储表
          storageAdmin.get().repairNamespace(tableSchema.getNamespace(), tableSchema.getOptions()); // 修复存储命名空间
        }
        logger.info("Repairing the namespace {} succeeded", tableSchema.getNamespace()); // 记录修复成功的日志
      } catch (ExecutionException e) { // 捕获执行异常
        throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
      }
    }
  }

  public void repairTables(List<TableSchema> tableSchemaList) throws SchemaLoaderException { // 修复表的方法，用于修复损坏或不一致的表结构
    for (TableSchema tableSchema : tableSchemaList) { // 遍历表模式列表
      String namespace = tableSchema.getNamespace(); // 获取表的命名空间
      String tableName = tableSchema.getTable(); // 获取表的名称
      try { // 开始异常捕获
        if (tableSchema.isTransactionTable()) { // 如果是事务表
          transactionAdmin // 调用事务管理器
              .get() // 获取事务管理器实例
              .repairTable( // 修复事务表
                  namespace, tableName, tableSchema.getTableMetadata(), tableSchema.getOptions()); // 传入命名空间、表名、表元数据和配置选项
        } else { // 如果是存储表
          storageAdmin // 调用存储管理器
              .get() // 获取存储管理器实例
              .repairTable( // 修复存储表
                  namespace, tableName, tableSchema.getTableMetadata(), tableSchema.getOptions()); // 传入命名空间、表名、表元数据和配置选项
        }
        logger.info("Repairing the table {} in the namespace {} succeeded", tableName, namespace); // 记录修复成功的日志
      } catch (ExecutionException e) { // 捕获执行异常
        throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
      }
    }
  }

  private void createNamespace(String namespace, Map<String, String> options) // 创建命名空间的私有方法，接收命名空间名称和配置选项
      throws SchemaLoaderException { // 声明可能抛出模式加载器异常
    try { // 开始异常捕获
      // 始终使用transactionAdmin，因为我们不确定这个命名空间是用于事务还是存储
      transactionAdmin.get().createNamespace(namespace, true, options); // 通过事务管理器创建命名空间，第二个参数true表示协调命名空间
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  private void createTable(TableSchema tableSchema) throws SchemaLoaderException { // 创建表的私有方法，接收表模式作为参数
    String namespace = tableSchema.getNamespace(); // 获取表的命名空间
    String tableName = tableSchema.getTable(); // 获取表的名称
    try { // 开始异常捕获
      if (tableSchema.isTransactionTable()) { // 如果是事务表
        transactionAdmin // 调用事务管理器
            .get() // 获取事务管理器实例
            .createTable( // 创建事务表
                namespace, tableName, tableSchema.getTableMetadata(), tableSchema.getOptions()); // 传入命名空间、表名、表元数据和配置选项
      } else { // 如果是存储表
        storageAdmin // 调用存储管理器
            .get() // 获取存储管理器实例
            .createTable( // 创建存储表
                namespace, tableName, tableSchema.getTableMetadata(), tableSchema.getOptions()); // 传入命名空间、表名、表元数据和配置选项
      }
      logger.info("Creating the table {} in the namespace {} succeeded", tableName, namespace); // 记录创建成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  public void deleteTables(List<TableSchema> tableSchemaList) throws SchemaLoaderException { // 删除表的方法，接收表模式列表作为参数，批量删除数据库表
    Set<String> namespaces = new HashSet<>(); // 创建集合，用于存储需要检查的命名空间
    for (TableSchema tableSchema : tableSchemaList) { // 遍历表模式列表
      String namespace = tableSchema.getNamespace(); // 获取表的命名空间
      String tableName = tableSchema.getTable(); // 获取表的名称
      boolean isTransactional = tableSchema.isTransactionTable(); // 判断是否为事务表

      if (!tableExists(namespace, tableName, isTransactional)) { // 检查表是否存在
        logger.warn("Table {} in the namespace {} doesn't exist", tableName, namespace); // 如果表不存在，记录警告日志
      } else { // 如果表存在
        dropTable(namespace, tableName, isTransactional); // 删除表
        namespaces.add(namespace); // 将命名空间添加到集合中，以便后续检查是否需要删除
      }
    }
    dropNamespaces(namespaces); // 删除空的命名空间
  }

  private void dropTable(String namespace, String tableName, boolean isTransactional) // 删除表的私有方法，接收命名空间、表名和是否为事务表的标志
      throws SchemaLoaderException { // 声明可能抛出模式加载器异常
    try { // 开始异常捕获
      if (isTransactional) { // 如果是事务表
        transactionAdmin.get().dropTable(namespace, tableName); // 通过事务管理器删除表
      } else { // 如果是存储表
        storageAdmin.get().dropTable(namespace, tableName); // 通过存储管理器删除表
      }
      logger.info("Deleting the table {} in the namespace {} succeeded", tableName, namespace); // 记录删除成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  private void dropNamespaces(Set<String> namespaces) throws SchemaLoaderException { // 删除命名空间的私有方法，接收命名空间集合作为参数
    for (String namespace : namespaces) { // 遍历命名空间集合
      try { // 开始异常捕获
        // 始终使用transactionAdmin，因为我们不确定这个命名空间是用于事务还是存储
        if (transactionAdmin.get().getNamespaceTableNames(namespace).isEmpty()) { // 检查命名空间是否为空（没有表）
          transactionAdmin.get().dropNamespace(namespace, true); // 如果为空，则删除命名空间，第二个参数true表示协调命名空间
        }
      } catch (ExecutionException e) { // 捕获执行异常
        throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
      }
    }
  }

  private boolean tableExists(String namespace, String tableName, boolean isTransactional) // 检查表是否存在的私有方法，接收命名空间、表名和是否为事务表的标志
      throws SchemaLoaderException { // 声明可能抛出模式加载器异常
    try { // 开始异常捕获
      if (isTransactional) { // 如果是事务表
        return transactionAdmin.get().tableExists(namespace, tableName); // 通过事务管理器检查表是否存在
      } else { // 如果是存储表
        return storageAdmin.get().tableExists(namespace, tableName); // 通过存储管理器检查表是否存在
      }
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  public void createCoordinatorTables(Map<String, String> options) throws SchemaLoaderException { // 创建协调器表的方法，用于创建Consensus Commit协议所需的协调器表
    if (coordinatorTablesExist()) { // 检查协调器表是否已存在
      logger.warn("The coordinator tables already exist"); // 如果已存在，记录警告日志
      return; // 直接返回，不执行创建操作
    }
    try { // 开始异常捕获
      transactionAdmin.get().createCoordinatorTables(options); // 通过事务管理器创建协调器表
      logger.info("Creating the coordinator tables succeeded"); // 记录创建成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  public void dropCoordinatorTables() throws SchemaLoaderException { // 删除协调器表的方法，用于删除Consensus Commit协议所需的协调器表
    if (!coordinatorTablesExist()) { // 检查协调器表是否存在
      logger.warn("The coordinator tables don't exist"); // 如果不存在，记录警告日志
      return; // 直接返回，不执行删除操作
    }
    try { // 开始异常捕获
      transactionAdmin.get().dropCoordinatorTables(); // 通过事务管理器删除协调器表
      logger.info("Deleting the coordinator tables succeeded"); // 记录删除成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  private boolean coordinatorTablesExist() throws SchemaLoaderException { // 检查协调器表是否存在的私有方法
    try { // 开始异常捕获
      return transactionAdmin.get().coordinatorTablesExist(); // 通过事务管理器检查协调器表是否存在
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  public void repairCoordinatorTables(Map<String, String> options) throws SchemaLoaderException { // 修复协调器表的方法，用于修复损坏的协调器表
    try { // 开始异常捕获
      transactionAdmin.get().repairCoordinatorTables(options); // 通过事务管理器修复协调器表
      logger.info("Repairing the coordinator tables succeeded"); // 记录修复成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  public void createReplicationTables(Map<String, String> options) throws SchemaLoaderException { // 创建复制表的方法，用于创建数据复制所需的系统表
    if (replicationTablesExist()) { // 检查复制表是否已存在
      logger.warn("The replication tables already exist"); // 如果已存在，记录警告日志
      return; // 直接返回，不执行创建操作
    }
    try { // 开始异常捕获
      transactionAdmin.get().createReplicationTables(options); // 通过事务管理器创建复制表
      logger.info("Creating the replication tables succeeded"); // 记录创建成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  public void dropReplicationTables() throws SchemaLoaderException { // 删除复制表的方法，用于删除数据复制所需的系统表
    if (!replicationTablesExist()) { // 检查复制表是否存在
      logger.warn("The replication tables don't exist"); // 如果不存在，记录警告日志
      return; // 直接返回，不执行删除操作
    }
    try { // 开始异常捕获
      transactionAdmin.get().dropReplicationTables(); // 通过事务管理器删除复制表
      logger.info("Deleting the replication tables succeeded"); // 记录删除成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  private boolean replicationTablesExist() throws SchemaLoaderException { // 检查复制表是否存在的私有方法
    try { // 开始异常捕获
      return transactionAdmin.get().replicationTablesExist(); // 通过事务管理器检查复制表是否存在
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  public void repairReplicationTables(Map<String, String> options) throws SchemaLoaderException { // 修复复制表的方法，用于修复损坏的复制表
    try { // 开始异常捕获
      transactionAdmin.get().repairReplicationTables(options); // 通过事务管理器修复复制表
      logger.info("Repairing the replication tables succeeded"); // 记录修复成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  public void alterTables(List<TableSchema> tableSchemaList, Map<String, String> options) // 修改表结构的方法，接收表模式列表和配置选项，用于批量修改表结构
      throws SchemaLoaderException { // 声明可能抛出模式加载器异常
    for (TableSchema tableSchema : tableSchemaList) { // 遍历表模式列表
      String namespace = tableSchema.getNamespace(); // 获取表的命名空间
      String table = tableSchema.getTable(); // 获取表的名称
      boolean isTransactional = tableSchema.isTransactionTable(); // 判断是否为事务表

      try { // 开始异常捕获
        if (!tableExists(namespace, table, isTransactional)) { // 检查表是否存在
          throw new IllegalArgumentException( // 如果表不存在，抛出非法参数异常
              SchemaLoaderError.TABLE_NOT_FOUND.buildMessage( // 构建表未找到的错误消息
                  ScalarDbUtils.getFullTableName(namespace, table))); // 获取完整的表名（命名空间.表名）
        }
        TableMetadata currentMetadata = getCurrentTableMetadata(namespace, table, isTransactional); // 获取当前的表元数据
        TableMetadataAlteration metadataAlteration = // 计算表元数据的变更
            alterationProcessor.computeAlteration( // 通过变更处理器计算变更
                namespace, table, currentMetadata, tableSchema.getTableMetadata()); // 传入命名空间、表名、当前元数据和目标元数据
        if (metadataAlteration.hasAlterations()) { // 检查是否有变更
          alterTable(namespace, table, isTransactional, metadataAlteration, options); // 如果有变更，执行表结构修改
        } else { // 如果没有变更
          logger.info( // 记录信息日志
              String.format("No alterations were detected for the table %s.%s", namespace, table)); // 提示表没有检测到变更
        }
      } catch (ExecutionException e) { // 捕获执行异常
        throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
      }
    }
  }

  private TableMetadata getCurrentTableMetadata( // 获取当前表元数据的私有方法
      String namespace, String table, boolean isTransactional) throws ExecutionException { // 接收命名空间、表名和是否为事务表的标志，声明可能抛出执行异常
    if (isTransactional) { // 如果是事务表
      return transactionAdmin.get().getTableMetadata(namespace, table); // 通过事务管理器获取表元数据
    } else { // 如果是存储表
      return storageAdmin.get().getTableMetadata(namespace, table); // 通过存储管理器获取表元数据
    }
  }

  private void alterTable( // 修改表结构的私有方法
      String namespace, // 命名空间参数
      String table, // 表名参数
      boolean isTransactional, // 是否为事务表的标志
      TableMetadataAlteration metadataAlteration, // 表元数据变更对象
      Map<String, String> options) // 配置选项
      throws ExecutionException { // 声明可能抛出执行异常
    addNewColumnsToTable(namespace, table, metadataAlteration, isTransactional); // 向表中添加新列
    addNewSecondaryIndexesToTable(namespace, table, metadataAlteration, isTransactional, options); // 向表中添加新的二级索引
    deleteSecondaryIndexesFromTable(namespace, table, metadataAlteration, isTransactional); // 从表中删除二级索引
  }

  private void deleteSecondaryIndexesFromTable( // 从表中删除二级索引的私有方法
      String namespace, // 命名空间参数
      String table, // 表名参数
      TableMetadataAlteration alteredMetadata, // 变更后的元数据对象
      boolean isTransactional) // 是否为事务表的标志
      throws ExecutionException { // 声明可能抛出执行异常
    for (String deletedIndex : alteredMetadata.getDeletedSecondaryIndexNames()) { // 遍历需要删除的二级索引名称列表
      if (isTransactional) { // 如果是事务表
        transactionAdmin.get().dropIndex(namespace, table, deletedIndex); // 通过事务管理器删除索引
      } else { // 如果是存储表
        storageAdmin.get().dropIndex(namespace, table, deletedIndex); // 通过存储管理器删除索引
      }
      logger.info( // 记录信息日志
          String.format( // 格式化日志消息
              "Deleting the secondary index %s from the table %s.%s succeeded", // 删除索引成功的消息模板
              deletedIndex, namespace, table)); // 填充索引名称、命名空间和表名
    }
  }

  private void addNewSecondaryIndexesToTable( // 向表中添加新的二级索引的私有方法
      String namespace, // 命名空间参数
      String table, // 表名参数
      TableMetadataAlteration alteredMetadata, // 变更后的元数据对象
      boolean isTransactional, // 是否为事务表的标志
      Map<String, String> options) // 配置选项
      throws ExecutionException { // 声明可能抛出执行异常
    for (String addedIndex : alteredMetadata.getAddedSecondaryIndexNames()) { // 遍历需要添加的二级索引名称列表
      if (isTransactional) { // 如果是事务表
        transactionAdmin.get().createIndex(namespace, table, addedIndex, options); // 通过事务管理器创建索引
      } else { // 如果是存储表
        storageAdmin.get().createIndex(namespace, table, addedIndex, options); // 通过存储管理器创建索引
      }
      logger.info( // 记录信息日志
          String.format( // 格式化日志消息
              "Adding the secondary index %s to the table %s.%s succeeded", // 添加索引成功的消息模板
              addedIndex, namespace, table)); // 填充索引名称、命名空间和表名
    }
  }

  private void addNewColumnsToTable( // 向表中添加新列的私有方法
      String namespace, // 命名空间参数
      String table, // 表名参数
      TableMetadataAlteration alteredMetadata, // 变更后的元数据对象
      boolean isTransactional) // 是否为事务表的标志
      throws ExecutionException { // 声明可能抛出执行异常
    for (String addedColumn : alteredMetadata.getAddedColumnNames()) { // 遍历需要添加的列名称列表
      DataType addedColumnDataType = alteredMetadata.getAddedColumnDataTypes().get(addedColumn); // 获取新列的数据类型
      if (isTransactional) { // 如果是事务表
        transactionAdmin // 调用事务管理器
            .get() // 获取事务管理器实例
            .addNewColumnToTable(namespace, table, addedColumn, addedColumnDataType); // 向事务表添加新列
      } else { // 如果是存储表
        storageAdmin // 调用存储管理器
            .get() // 获取存储管理器实例
            .addNewColumnToTable(namespace, table, addedColumn, addedColumnDataType); // 向存储表添加新列
      }
      logger.info( // 记录信息日志
          String.format( // 格式化日志消息
              "Adding the column %s of type %s to the table %s.%s succeeded", // 添加列成功的消息模板
              addedColumn, addedColumnDataType, namespace, table)); // 填充列名、数据类型、命名空间和表名
    }
  }

  public void importTables(List<ImportTableSchema> tableSchemaList) throws SchemaLoaderException { // 导入表的方法，接收导入表模式列表，用于从现有数据库表导入表结构
    for (ImportTableSchema tableSchema : tableSchemaList) { // 遍历导入表模式列表
      String namespace = tableSchema.getNamespace(); // 获取表的命名空间
      String table = tableSchema.getTable(); // 获取表的名称
      try { // 开始异常捕获
        if (tableSchema.isTransactionTable()) { // 如果是事务表
          transactionAdmin // 调用事务管理器
              .get() // 获取事务管理器实例
              .importTable( // 导入事务表
                  namespace, table, tableSchema.getOptions(), tableSchema.getOverrideColumnsType()); // 传入命名空间、表名、配置选项和是否覆盖列类型
        } else { // 如果是存储表
          storageAdmin // 调用存储管理器
              .get() // 获取存储管理器实例
              .importTable( // 导入存储表
                  namespace, table, tableSchema.getOptions(), tableSchema.getOverrideColumnsType()); // 传入命名空间、表名、配置选项和是否覆盖列类型
        }
        logger.info("Importing the table {} in the namespace {} succeeded", table, namespace); // 记录导入成功的日志
      } catch (ExecutionException e) { // 捕获执行异常
        throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
      }
    }
  }

  public void upgrade(Map<String, String> options) throws SchemaLoaderException { // 升级环境的方法，用于升级ScalarDB环境到最新版本
    try { // 开始异常捕获
      // 从4.0.0版本开始，storage或transaction admin的upgrade()实现是相同的。
      // 这在未来可能会改变，但目前无论使用哪种admin都可以
      transactionAdmin.get().upgrade(options); // 通过事务管理器执行升级操作
      logger.info("Upgrading the environment succeeded."); // 记录升级成功的日志
    } catch (ExecutionException e) { // 捕获执行异常
      throw new SchemaLoaderException(e.getMessage(), e); // 抛出模式加载器异常，包装原始异常
    }
  }

  @Override // 重写AutoCloseable接口的close方法
  public void close() { // 关闭资源的方法，用于释放存储管理器和事务管理器资源
    if (storageAdminLoaded.get()) { // 检查存储管理器是否已加载
      storageAdmin.get().close(); // 如果已加载，则关闭存储管理器
    }
    if (transactionAdminLoaded.get()) { // 检查事务管理器是否已加载
      transactionAdmin.get().close(); // 如果已加载，则关闭事务管理器
    }
  }
}