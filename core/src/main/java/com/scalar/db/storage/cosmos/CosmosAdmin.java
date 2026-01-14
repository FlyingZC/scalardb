/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.scalar.db.storage.cosmos;

import static com.scalar.db.util.ScalarDbUtils.getFullTableName;

import com.azure.cosmos.CosmosClient;
import com.azure.cosmos.CosmosContainer;
import com.azure.cosmos.CosmosDatabase;
import com.azure.cosmos.CosmosException;
import com.azure.cosmos.implementation.NotFoundException;
import com.azure.cosmos.models.CompositePath;
import com.azure.cosmos.models.CompositePathSortOrder;
import com.azure.cosmos.models.CosmosContainerProperties;
import com.azure.cosmos.models.CosmosContainerResponse;
import com.azure.cosmos.models.CosmosItemRequestOptions;
import com.azure.cosmos.models.CosmosQueryRequestOptions;
import com.azure.cosmos.models.CosmosStoredProcedureProperties;
import com.azure.cosmos.models.ExcludedPath;
import com.azure.cosmos.models.IncludedPath;
import com.azure.cosmos.models.IndexingPolicy;
import com.azure.cosmos.models.PartitionKey;
import com.azure.cosmos.models.ThroughputProperties;
import com.azure.cosmos.util.CosmosPagedIterable;
import com.google.common.annotations.VisibleForTesting;
import com.google.inject.Inject;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.StorageInfoImpl;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 线程安全注解，表示该类是线程安全的
public class CosmosAdmin implements DistributedStorageAdmin { // CosmosAdmin类：负责管理Azure Cosmos DB的数据库和容器（表）操作，实现DistributedStorageAdmin接口，提供表和命名空间的创建、删除、元数据管理等核心功能
  public static final String REQUEST_UNIT = "ru"; // 请求单位配置键名，用于指定Cosmos DB的吞吐量单位
  public static final String DEFAULT_REQUEST_UNIT = "400"; // 默认请求单位值，表示默认400 RU的吞吐量
  public static final String NO_SCALING = "no-scaling"; // 禁用自动扩展配置键名
  public static final String DEFAULT_NO_SCALING = "false"; // 默认不禁用自动扩展

  public static final String TABLE_METADATA_CONTAINER = "metadata"; // 存储表元数据的容器名称
  public static final String NAMESPACES_CONTAINER = "namespaces"; // 存储命名空间列表的容器名称
  private static final String ID = "id"; // Cosmos DB文档的ID字段名
  private static final String CONCATENATED_PARTITION_KEY = "concatenatedPartitionKey"; // 拼接后的分区键字段名，用于存储ScalarDB的完整分区键
  private static final String PARTITION_KEY_PATH = "/" + CONCATENATED_PARTITION_KEY; // Cosmos DB分区键路径，指向拼接分区键字段
  private static final String CLUSTERING_KEY_PATH_PREFIX = "/clusteringKey/"; // 聚簇键路径前缀，用于索引聚簇键
  private static final String SECONDARY_INDEX_KEY_PATH_PREFIX = "/values/"; // 二级索引键路径前缀，用于索引二级索引列
  private static final String EXCLUDED_PATH = "/*"; // 排除索引路径，表示排除所有其他路径的索引以提高性能
  @VisibleForTesting public static final String STORED_PROCEDURE_FILE_NAME = "mutate.js"; // 存储过程文件名，用于批量操作
  private static final String STORED_PROCEDURE_PATH = // 存储过程资源路径，指向类路径下的mutate.js文件
      "cosmosdb_stored_procedure/" + STORED_PROCEDURE_FILE_NAME;
  private static final StorageInfo STORAGE_INFO = // 存储信息常量，描述Cosmos DB的存储特性
      new StorageInfoImpl(
          "cosmos", // 存储类型标识
          StorageInfo.MutationAtomicityUnit.PARTITION, // 原子性单元为分区级别
          // No limit on the number of mutations
          Integer.MAX_VALUE, // 无限制的变更操作数量
          false); // 不支持跨分区事务

  private final CosmosClient client; // Azure Cosmos DB客户端，用于与Cosmos DB服务交互
  private final String metadataDatabase; // 元数据数据库名称，用于存储表元数据和命名空间信息

  @Inject // 依赖注入注解，通过Guice框架注入构造函数
  public CosmosAdmin(DatabaseConfig databaseConfig) { // 构造函数：通过数据库配置初始化CosmosAdmin，创建Cosmos客户端并设置元数据数据库名称
    CosmosConfig config = new CosmosConfig(databaseConfig); // 从数据库配置创建Cosmos配置对象
    client = CosmosUtils.buildCosmosClient(config); // 使用Cosmos工具类构建Cosmos客户端
    metadataDatabase = config.getMetadataDatabase(); // 获取元数据数据库名称
  }

  CosmosAdmin(CosmosClient client, CosmosConfig config) { // 测试用构造函数：直接使用提供的Cosmos客户端和配置对象
    this.client = client; // 设置Cosmos客户端
    metadataDatabase = config.getMetadataDatabase(); // 设置元数据数据库名称
  }

  @Override // 覆盖接口方法
  public void createTable( // 创建表方法：在指定命名空间中创建新表，包含表元数据和索引策略
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 参数：命名空间、表名、表元数据、配置选项
      throws ExecutionException { // 可能抛出执行异常
    try { // 开始异常处理
      createMetadataDatabaseAndNamespaceContainerIfNotExists(); // 确保元数据数据库和命名空间容器存在
      createTableInternal(namespace, table, metadata, false); // 内部创建表方法，false表示如果表已存在则抛出异常
    } catch (IllegalArgumentException e) { // 捕获非法参数异常
      throw e; // 重新抛出非法参数异常
    } catch (Exception e) { // 捕获其他异常
      throw new ExecutionException( // 抛出执行异常
          String.format("Creating the %s container failed", getFullTableName(namespace, table)), e); // 格式化错误消息，包含完整表名
    }
  }

  private void createTableInternal( // 内部创建表方法：执行实际的表创建逻辑
      String namespace, String table, TableMetadata metadata, boolean ifNotExists) // 参数：命名空间、表名、表元数据、是否不存在时创建
      throws ExecutionException { // 可能抛出执行异常
    checkMetadata(metadata); // 检查元数据有效性，如聚簇键不能为BLOB类型
    createContainer(namespace, table, metadata, ifNotExists); // 创建Cosmos DB容器
    upsertTableMetadata(namespace, table, metadata); // 将表元数据插入或更新到元数据容器
  }

  private void checkMetadata(TableMetadata metadata) { // 检查元数据方法：验证表元数据是否符合Cosmos DB的限制
    for (String clusteringKeyName : metadata.getClusteringKeyNames()) { // 遍历所有聚簇键名称
      if (metadata.getColumnDataType(clusteringKeyName) == DataType.BLOB) { // 检查聚簇键是否为BLOB类型
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.COSMOS_CLUSTERING_KEY_BLOB_TYPE_NOT_SUPPORTED.buildMessage( // 构建错误消息
                clusteringKeyName)); // 传递聚簇键名称
      }
    }
  }

  private void createContainer( // 创建容器方法：在Cosmos DB中创建新的容器（表）
      String database, String table, TableMetadata metadata, boolean ifNotExists) // 参数：数据库名、表名、表元数据、是否不存在时创建
      throws ExecutionException { // 可能抛出执行异常
    CosmosDatabase cosmosDatabase = client.getDatabase(database); // 获取Cosmos数据库对象
    CosmosContainerProperties properties = computeContainerProperties(table, metadata); // 计算容器属性，包括分区键和索引策略
    if (ifNotExists) { // 如果设置了不存在时创建
      cosmosDatabase.createContainerIfNotExists(properties); // 仅在容器不存在时创建
    } else { // 否则
      cosmosDatabase.createContainer(properties); // 直接创建容器，如果已存在则抛出异常
    }
    addStoredProcedure(database, table, ifNotExists); // 添加存储过程到容器
  }

  private void addStoredProcedure(String namespace, String table, boolean ifNotExists) // 添加存储过程方法：将mutate.js存储过程添加到容器中
      throws ExecutionException { // 可能抛出执行异常
    CosmosDatabase cosmosDatabase = client.getDatabase(namespace); // 获取Cosmos数据库对象
    CosmosStoredProcedureProperties storedProcedureProperties = // 创建存储过程属性对象
        computeContainerStoredProcedureProperties(); // 计算存储过程属性

    if (ifNotExists && storedProcedureExists(namespace, table)) { // 如果设置了不存在时创建且存储过程已存在
      return; // 直接返回，不重复创建
    }
    cosmosDatabase // 获取数据库对象
        .getContainer(table) // 获取容器对象
        .getScripts() // 获取脚本管理器
        .createStoredProcedure(storedProcedureProperties); // 创建存储过程
  }

  private boolean storedProcedureExists(String namespace, String table) { // 检查存储过程是否存在方法
    try { // 开始异常处理
      client // 获取Cosmos客户端
          .getDatabase(namespace) // 获取数据库
          .getContainer(table) // 获取容器
          .getScripts() // 获取脚本管理器
          .getStoredProcedure(STORED_PROCEDURE_FILE_NAME) // 获取存储过程
          .read(); // 读取存储过程
      return true; // 存储过程存在，返回true
    } catch (CosmosException e) { // 捕获Cosmos异常
      if (e.getStatusCode() == CosmosErrorCode.NOT_FOUND.get()) { // 如果状态码为404未找到
        return false; // 存储过程不存在，返回false
      }
      throw e; // 重新抛出其他Cosmos异常
    }
  }

  private CosmosStoredProcedureProperties computeContainerStoredProcedureProperties() // 计算存储过程属性方法：从资源文件读取存储过程代码并创建属性对象
      throws ExecutionException { // 可能抛出执行异常
    String storedProcedure; // 存储过程代码字符串
    try (InputStream storedProcedureInputStream = // 尝试打开存储过程文件的输入流
        getClass().getClassLoader().getResourceAsStream(STORED_PROCEDURE_PATH)) { // 从类路径加载资源
      assert storedProcedureInputStream != null; // 断言输入流不为空

      try (InputStreamReader inputStreamReader = // 创建输入流读取器
              new InputStreamReader(storedProcedureInputStream, StandardCharsets.UTF_8); // 使用UTF-8编码
          BufferedReader bufferedReader = new BufferedReader(inputStreamReader)) { // 创建缓冲读取器
        storedProcedure = // 读取所有行并拼接成字符串
            bufferedReader.lines().reduce("", (prev, cur) -> prev + cur + System.lineSeparator()); // 使用换行符连接每行
      }
    } catch (IOException e) { // 捕获IO异常
      throw new ExecutionException("Reading the stored procedure failed", e); // 抛出执行异常
    }

    return new CosmosStoredProcedureProperties(STORED_PROCEDURE_FILE_NAME, storedProcedure); // 返回存储过程属性对象
  }

  private CosmosContainerProperties computeContainerProperties( // 计算容器属性方法：根据表元数据创建Cosmos容器属性，包括分区键和索引策略
      String table, TableMetadata metadata) { // 参数：表名、表元数据
    IndexingPolicy indexingPolicy = computeIndexingPolicy(metadata); // 计算索引策略
    return new CosmosContainerProperties(table, PARTITION_KEY_PATH) // 创建容器属性对象，设置表名和分区键路径
        .setIndexingPolicy(indexingPolicy); // 设置索引策略
  }

  private IndexingPolicy computeIndexingPolicy(TableMetadata metadata) { // 计算索引策略方法：根据表元数据生成Cosmos DB的索引策略，包括聚簇键的复合索引和二级索引
    IndexingPolicy indexingPolicy = new IndexingPolicy(); // 创建索引策略对象
    List<IncludedPath> paths = new ArrayList<>(); // 创建包含路径列表，用于指定需要索引的路径

    if (metadata.getClusteringKeyNames().isEmpty()) { // 如果没有聚簇键
      paths.add(new IncludedPath(PARTITION_KEY_PATH + "/?")); // 只索引分区键路径
    } else { // 如果有聚簇键
      // Add a composite index when we have clustering keys
      List<CompositePath> compositePaths = new ArrayList<>(); // 创建复合路径列表，用于创建复合索引

      // Add concatenated partition key to the composite path first
      CompositePath partitionKeyCompositePath = new CompositePath(); // 创建分区键的复合路径
      partitionKeyCompositePath.setPath(PARTITION_KEY_PATH); // 设置分区键路径
      partitionKeyCompositePath.setOrder(CompositePathSortOrder.ASCENDING); // 设置分区键为升序
      compositePaths.add(partitionKeyCompositePath); // 添加到复合路径列表

      // Then, add clustering keys to the composite path
      metadata // 获取表元数据
          .getClusteringKeyNames() // 获取聚簇键名称列表
          .forEach( // 遍历每个聚簇键
              c -> { // c为聚簇键名称
                CompositePath compositePath = new CompositePath(); // 创建复合路径对象
                compositePath.setPath(CLUSTERING_KEY_PATH_PREFIX + c); // 设置聚簇键路径
                compositePath.setOrder( // 设置排序顺序
                    metadata.getClusteringOrder(c) == Order.ASC // 如果是升序
                        ? CompositePathSortOrder.ASCENDING // 则设置为升序
                        : CompositePathSortOrder.DESCENDING); // 否则设置为降序
                compositePaths.add(compositePath); // 添加到复合路径列表
              });

      indexingPolicy.setCompositeIndexes(Collections.singletonList(compositePaths)); // 设置复合索引
    }

    paths.addAll( // 添加二级索引路径
        metadata.getSecondaryIndexNames().stream() // 获取二级索引名称流
            .map(index -> new IncludedPath(SECONDARY_INDEX_KEY_PATH_PREFIX + index + "/?")) // 映射为包含路径对象
            .collect(Collectors.toList())); // 收集为列表

    if (!paths.isEmpty()) { // 如果包含路径列表不为空
      indexingPolicy.setIncludedPaths(paths); // 设置包含路径
    }
    indexingPolicy.setExcludedPaths(Collections.singletonList(new ExcludedPath(EXCLUDED_PATH))); // 设置排除路径，排除所有其他路径
    return indexingPolicy; // 返回索引策略
  }

  private void upsertTableMetadata(String namespace, String table, TableMetadata metadata) // 插入或更新表元数据方法：将表元数据存储到元数据容器中
      throws ExecutionException { // 可能抛出执行异常
    try { // 开始异常处理
      createMetadataDatabaseAndTableMetadataContainerIfNotExists(); // 确保元数据数据库和表元数据容器存在

      CosmosTableMetadata cosmosTableMetadata = // 转换为Cosmos表元数据对象
          convertToCosmosTableMetadata(getFullTableName(namespace, table), metadata); // 传递完整表名和表元数据
      getTableMetadataContainer().upsertItem(cosmosTableMetadata); // 插入或更新元数据项
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Putting the table metadata for the %s contained failed", // 错误消息模板
              getFullTableName(namespace, table)), // 完整表名
          e); // 原始异常
    }
  }

  private void createMetadataDatabaseAndTableMetadataContainerIfNotExists() { // 创建元数据数据库和表元数据容器方法：确保元数据基础设施存在
    ThroughputProperties manualThroughput = // 创建手动吞吐量属性
        ThroughputProperties.createManualThroughput(Integer.parseInt(DEFAULT_REQUEST_UNIT)); // 使用默认请求单位
    client.createDatabaseIfNotExists(metadataDatabase, manualThroughput); // 创建元数据数据库（如果不存在）
    CosmosContainerProperties containerProperties = // 创建容器属性对象
        new CosmosContainerProperties(TABLE_METADATA_CONTAINER, "/id"); // 设置容器名称和分区键路径
    client.getDatabase(metadataDatabase).createContainerIfNotExists(containerProperties); // 创建表元数据容器（如果不存在）
  }

  private CosmosContainer getTableMetadataContainer() { // 获取表元数据容器方法：返回存储表元数据的Cosmos容器
    return client.getDatabase(metadataDatabase).getContainer(TABLE_METADATA_CONTAINER); // 获取元数据数据库中的表元数据容器
  }

  private CosmosTableMetadata convertToCosmosTableMetadata( // 转换为Cosmos表元数据方法：将ScalarDB表元数据转换为Cosmos DB格式
      String fullTableName, TableMetadata tableMetadata) { // 参数：完整表名、ScalarDB表元数据
    Map<String, String> clusteringOrders = // 创建聚簇键排序映射
        tableMetadata.getClusteringKeyNames().stream() // 获取聚簇键名称流
            .collect(Collectors.toMap(c -> c, c -> tableMetadata.getClusteringOrder(c).name())); // 收集为名称到排序的映射
    Map<String, String> columnTypeByName = new HashMap<>(); // 创建列类型映射
    tableMetadata // 获取表元数据
        .getColumnNames() // 获取列名称列表
        .forEach( // 遍历每列
            columnName -> // columnName为列名
                columnTypeByName.put( // 添加到映射
                    columnName, tableMetadata.getColumnDataType(columnName).name().toLowerCase())); // 列名映射为小写的类型名称
    return CosmosTableMetadata.newBuilder() // 创建Cosmos表元数据构建器
        .id(fullTableName) // 设置完整表名作为ID
        .partitionKeyNames(tableMetadata.getPartitionKeyNames()) // 设置分区键名称列表
        .clusteringKeyNames(tableMetadata.getClusteringKeyNames()) // 设置聚簇键名称列表
        .clusteringOrders(clusteringOrders) // 设置聚簇键排序映射
        .secondaryIndexNames(tableMetadata.getSecondaryIndexNames()) // 设置二级索引名称列表
        .columns(columnTypeByName) // 设置列类型映射
        .build(); // 构建Cosmos表元数据对象
  }

  @Override // 覆盖接口方法
  public void createNamespace(String namespace, Map<String, String> options) // 创建命名空间方法：在Cosmos DB中创建新的数据库（命名空间）
      throws ExecutionException { // 可能抛出执行异常
    try { // 开始异常处理
      client.createDatabase(namespace, calculateThroughput(options)); // 创建数据库并设置吞吐量
      createMetadataDatabaseAndNamespaceContainerIfNotExists(); // 确保元数据数据库和命名空间容器存在
      getNamespacesContainer().createItem(new CosmosNamespace(namespace)); // 在命名空间容器中创建命名空间项
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException(String.format("Creating the %s database failed", namespace), e); // 抛出执行异常
    }
  }

  @Override // 覆盖接口方法
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表方法：删除指定的Cosmos容器及其元数据
    CosmosDatabase database = client.getDatabase(namespace); // 获取数据库对象
    try { // 开始异常处理
      database.getContainer(table).delete(); // 删除容器
      deleteTableMetadata(namespace, table); // 删除表元数据
      deleteMetadataDatabaseIfEmpty(); // 如果元数据数据库为空则删除
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          String.format("Deleting the %s container failed", getFullTableName(namespace, table)), e); // 格式化错误消息
    }
  }

  private void deleteTableMetadata(String namespace, String table) throws ExecutionException { // 删除表元数据方法：从元数据容器中删除指定表的元数据
    String fullTableName = getFullTableName(namespace, table); // 获取完整表名
    try { // 开始异常处理
      getTableMetadataContainer() // 获取表元数据容器
          .deleteItem( // 删除元数据项
              fullTableName, new PartitionKey(fullTableName), new CosmosItemRequestOptions()); // 使用完整表名作为分区键
      // Delete the table metadata container if there is no more metadata stored
      if (!getTableMetadataContainer() // 如果表元数据容器中没有更多元数据
          .queryItems( // 查询元数据容器
              "SELECT 1 FROM " + TABLE_METADATA_CONTAINER + " OFFSET 0 LIMIT 1", // 查询是否存在任何元数据
              new CosmosQueryRequestOptions(), // 查询选项
              Object.class) // 结果类型
          .stream() // 转换为流
          .findFirst() // 获取第一个结果
          .isPresent()) { // 检查是否存在
        getTableMetadataContainer().delete(); // 删除表元数据容器
      }
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Deleting the table metadata for the %s container failed", // 错误消息模板
              getFullTableName(namespace, table)), // 完整表名
          e); // 原始异常
    }
  }

  @Override // 覆盖接口方法
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间方法：删除指定的数据库及其元数据
    try { // 开始异常处理
      Set<String> remainingTables = getRawTableNames(namespace); // 获取数据库中剩余的容器名称
      if (!remainingTables.isEmpty()) { // 如果还有剩余的容器
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.NAMESPACE_WITH_NON_SCALARDB_TABLES_CANNOT_BE_DROPPED.buildMessage( // 构建错误消息
                namespace, remainingTables)); // 传递命名空间和剩余表名
      }
      client.getDatabase(namespace).delete(); // 删除数据库
      getNamespacesContainer() // 获取命名空间容器
          .deleteItem(new CosmosNamespace(namespace), new CosmosItemRequestOptions()); // 删除命名空间项
      deleteMetadataDatabaseIfEmpty(); // 如果元数据数据库为空则删除
    } catch (IllegalArgumentException e) { // 捕获非法参数异常
      throw e; // 重新抛出非法参数异常
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException(String.format("Deleting the %s database failed", namespace), e); // 抛出执行异常
    }
  }

  private void deleteMetadataDatabaseIfEmpty() { // 删除元数据数据库方法：如果元数据数据库只包含命名空间容器则删除整个元数据数据库
    Set<String> namespaces = // 获取命名空间列表
        getNamespacesContainer() // 获取命名空间容器
            .queryItems( // 查询命名空间
                "SELECT * FROM container OFFSET 0 LIMIT 2", // 查询最多2个命名空间
                new CosmosQueryRequestOptions(), // 查询选项
                CosmosNamespace.class) // 结果类型
            .stream() // 转换为流
            .map(CosmosNamespace::getId) // 提取命名空间ID
            .collect(Collectors.toSet()); // 收集为集合

    boolean onlyMetadataNamespaceLeft = // 检查是否只剩下元数据命名空间
        namespaces.size() == 1 && namespaces.contains(metadataDatabase); // 如果只有一个命名空间且为元数据数据库
    if (!onlyMetadataNamespaceLeft) { // 如果不是只剩下元数据命名空间
      return; // 直接返回，不删除
    }

    // Delete the metadata database if there is only the namespaces container left
    CosmosDatabase database = client.getDatabase(metadataDatabase); // 获取元数据数据库
    Iterator<CosmosContainerProperties> iterator = database.readAllContainers().iterator(); // 获取所有容器的迭代器

    Set<String> containers = new HashSet<>(); // 创建容器名称集合
    int count = 0; // 计数器
    while (iterator.hasNext()) { // 遍历容器
      containers.add(iterator.next().getId()); // 添加容器ID到集合
      // Only need to fetch the first two containers
      if (count++ == 2) { // 如果已经获取了前两个容器
        break; // 停止遍历
      }
    }
    if (containers.size() == 1 && containers.contains(NAMESPACES_CONTAINER)) { // 如果只有一个容器且为命名空间容器
      database.delete(); // 删除元数据数据库
    }
  }

  @Override // 覆盖接口方法
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表方法：删除指定容器中的所有数据
    try { // 开始异常处理
      CosmosDatabase database = client.getDatabase(namespace); // 获取数据库对象
      CosmosContainer container = database.getContainer(table); // 获取容器对象

      CosmosPagedIterable<Record> records = // 查询容器中的所有记录
          container.queryItems( // 执行查询
              "SELECT t." + ID + ", t." + CONCATENATED_PARTITION_KEY + " FROM " + "t", // 查询ID和拼接分区键
              new CosmosQueryRequestOptions(), // 查询选项
              Record.class); // 结果类型
      records.forEach( // 遍历每条记录
          record -> // record为记录对象
              container.deleteItem( // 删除记录
                  record.getId(), // 使用记录ID
                  new PartitionKey(record.getConcatenatedPartitionKey()), // 使用拼接分区键作为分区键
                  new CosmosItemRequestOptions())); // 请求选项
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          String.format("Truncating the %s container failed", getFullTableName(namespace, table)), e); // 格式化错误消息
    }
  }

  @Override // 覆盖接口方法
  public void createIndex( // 创建索引方法：为指定表的列创建二级索引
      String namespace, String table, String columnName, Map<String, String> options) // 参数：命名空间、表名、列名、配置选项
      throws ExecutionException { // 可能抛出执行异常
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取当前表元数据
    TableMetadata newTableMetadata = // 创建新的表元数据，添加二级索引
        TableMetadata.newBuilder(tableMetadata).addSecondaryIndex(columnName).build(); // 添加二级索引列名

    updateIndexingPolicy(namespace, table, newTableMetadata); // 更新索引策略

    // update metadata
    upsertTableMetadata(namespace, table, newTableMetadata); // 更新表元数据
  }

  @Override // 覆盖接口方法
  public void dropIndex(String namespace, String table, String columnName) // 删除索引方法：删除指定表的二级索引
      throws ExecutionException { // 可能抛出执行异常
    TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取当前表元数据
    TableMetadata newTableMetadata = // 创建新的表元数据，删除二级索引
        TableMetadata.newBuilder(tableMetadata).removeSecondaryIndex(columnName).build(); // 删除二级索引列名

    updateIndexingPolicy(namespace, table, newTableMetadata); // 更新索引策略

    // update metadata
    upsertTableMetadata(namespace, table, newTableMetadata); // 更新表元数据
  }

  private void updateIndexingPolicy( // 更新索引策略方法：根据新的表元数据更新Cosmos容器的索引策略
      String databaseName, String containerName, TableMetadata newTableMetadata) // 参数：数据库名、容器名、新表元数据
      throws ExecutionException { // 可能抛出执行异常
    CosmosDatabase database = client.getDatabase(databaseName); // 获取数据库对象
    try { // 开始异常处理
      // get the existing container properties
      CosmosContainerResponse response = // 获取容器响应
          database.createContainerIfNotExists(containerName, PARTITION_KEY_PATH); // 确保容器存在
      CosmosContainerProperties properties = response.getProperties(); // 获取容器属性

      // set the new index policy to the container properties
      properties.setIndexingPolicy(computeIndexingPolicy(newTableMetadata)); // 设置新的索引策略

      // update the container properties
      database.getContainer(containerName).replace(properties); // 替换容器属性
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Updating the indexing policy for the %s table failed", // 错误消息模板
              getFullTableName(databaseName, containerName)), // 完整表名
          e); // 原始异常
    }
  }

  @Override // 覆盖接口方法
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表元数据方法：从元数据容器中读取指定表的元数据
    try { // 开始异常处理
      String fullName = getFullTableName(namespace, table); // 获取完整表名
      CosmosTableMetadata cosmosTableMetadata = readTableMetadata(fullName); // 读取Cosmos表元数据
      if (cosmosTableMetadata == null) { // 如果元数据不存在
        return null; // 返回null
      }
      return convertToTableMetadata(cosmosTableMetadata); // 转换为ScalarDB表元数据并返回
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Getting the table metadata for the %s container failed", // 错误消息模板
              getFullTableName(namespace, table)), // 完整表名
          e); // 原始异常
    }
  }

  private CosmosTableMetadata readTableMetadata(String fullName) { // 读取表元数据方法：从元数据容器中读取指定表的Cosmos元数据
    try { // 开始异常处理
      return getTableMetadataContainer() // 获取表元数据容器
          .readItem(fullName, new PartitionKey(fullName), CosmosTableMetadata.class) // 读取元数据项
          .getItem(); // 获取项目对象
    } catch (NotFoundException e) { // 捕获未找到异常
      // The specified table is not found
      return null; // 返回null表示表不存在
    }
  }

  private TableMetadata convertToTableMetadata(CosmosTableMetadata cosmosTableMetadata) // 转换为表元数据方法：将Cosmos表元数据转换为ScalarDB格式
      throws ExecutionException { // 可能抛出执行异常
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建表元数据构建器

    for (Entry<String, String> entry : cosmosTableMetadata.getColumns().entrySet()) { // 遍历列类型映射
      builder.addColumn(entry.getKey(), convertDataType(entry.getValue())); // 添加列名和数据类型
    }
    cosmosTableMetadata.getPartitionKeyNames().forEach(builder::addPartitionKey); // 添加分区键名称
    cosmosTableMetadata // 获取Cosmos表元数据
        .getClusteringKeyNames() // 获取聚簇键名称列表
        .forEach( // 遍历每个聚簇键
            n -> // n为聚簇键名称
                builder.addClusteringKey( // 添加聚簇键
                    n, Order.valueOf(cosmosTableMetadata.getClusteringOrders().get(n)))); // 设置排序顺序
    cosmosTableMetadata.getSecondaryIndexNames().forEach(builder::addSecondaryIndex); // 添加二级索引名称
    return builder.build(); // 构建并返回表元数据
  }

  private DataType convertDataType(String columnType) throws ExecutionException { // 转换数据类型方法：将字符串类型转换为ScalarDB数据类型
    switch (columnType) { // 根据类型字符串切换
      case "int": // 如果是int
        return DataType.INT; // 返回INT类型
      case "bigint": // 如果是bigint
        return DataType.BIGINT; // 返回BIGINT类型
      case "float": // 如果是float
        return DataType.FLOAT; // 返回FLOAT类型
      case "double": // 如果是double
        return DataType.DOUBLE; // 返回DOUBLE类型
      case "text": // 如果是text
        return DataType.TEXT; // 返回TEXT类型
      case "boolean": // 如果是boolean
        return DataType.BOOLEAN; // 返回BOOLEAN类型
      case "blob": // 如果是blob
        return DataType.BLOB; // 返回BLOB类型
      case "date": // 如果是date
        return DataType.DATE; // 返回DATE类型
      case "time": // 如果是time
        return DataType.TIME; // 返回TIME类型
      case "timestamp": // 如果是timestamp
        return DataType.TIMESTAMP; // 返回TIMESTAMP类型
      case "timestamptz": // 如果是timestamptz
        return DataType.TIMESTAMPTZ; // 返回TIMESTAMPTZ类型
      default: // 默认情况
        throw new ExecutionException("Unknown column type: " + columnType); // 抛出执行异常
    }
  }

  @Override // 覆盖接口方法
  public void close() { // 关闭方法：关闭Cosmos客户端，释放资源
    client.close(); // 关闭Cosmos客户端
  }

  private ThroughputProperties calculateThroughput(Map<String, String> options) { // 计算吞吐量方法：根据配置选项计算Cosmos DB的吞吐量属性
    int ru = Integer.parseInt(options.getOrDefault(REQUEST_UNIT, DEFAULT_REQUEST_UNIT)); // 获取请求单位，默认为400
    boolean noScaling = Boolean.parseBoolean(options.getOrDefault(NO_SCALING, DEFAULT_NO_SCALING)); // 获取是否禁用自动扩展，默认为false
    if (ru < 4000 || noScaling) { // 如果请求单位小于4000或禁用自动扩展
      return ThroughputProperties.createManualThroughput(ru); // 创建手动吞吐量
    } else { // 否则
      return ThroughputProperties.createAutoscaledThroughput(ru); // 创建自动扩展吞吐量
    }
  }

  @Override // 覆盖接口方法
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在方法：验证指定的命名空间（数据库）是否存在
    try { // 开始异常处理
      getNamespacesContainer() // 获取命名空间容器
          .readItem(namespace, new PartitionKey(namespace), CosmosNamespace.class); // 尝试读取命名空间项
      return true; // 读取成功，命名空间存在
    } catch (RuntimeException e) { // 捕获运行时异常
      if (e instanceof CosmosException // 如果是Cosmos异常
          && ((CosmosException) e).getStatusCode() == CosmosErrorCode.NOT_FOUND.get()) { // 且状态码为404未找到
        return false; // 命名空间不存在，返回false
      }
      throw new ExecutionException( // 抛出执行异常
          String.format("Checking if the %s database exists failed", namespace), e); // 格式化错误消息
    }
  }

  @Override // 覆盖接口方法
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间方法：确保命名空间存在，如果不存在则创建
      throws ExecutionException { // 可能抛出执行异常
    try { // 开始异常处理
      client.createDatabaseIfNotExists(namespace, calculateThroughput(options)); // 确保数据库存在
      createMetadataDatabaseAndNamespaceContainerIfNotExists(); // 确保元数据数据库和命名空间容器存在
      getNamespacesContainer().upsertItem(new CosmosNamespace(namespace)); // 插入或更新命名空间项
    } catch (CosmosException e) { // 捕获Cosmos异常
      throw new ExecutionException(String.format("Repairing the %s database failed", namespace), e); // 抛出执行异常
    }
  }

  @Override // 覆盖接口方法
  public void repairTable( // 修复表方法：确保表存在，如果不存在则创建
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 参数：命名空间、表名、表元数据、配置选项
      throws ExecutionException { // 可能抛出执行异常
    try { // 开始异常处理
      createTableInternal(namespace, table, metadata, true); // 内部创建表，true表示如果表已存在则不报错
      updateIndexingPolicy(namespace, table, metadata); // 更新索引策略
    } catch (IllegalArgumentException e) { // 捕获非法参数异常
      throw e; // 重新抛出非法参数异常
    } catch (Exception e) { // 捕获其他异常
      throw new ExecutionException( // 抛出执行异常
          String.format("Repairing the %s container failed", getFullTableName(namespace, table)), e); // 格式化错误消息
    }
  }

  @Override // 覆盖接口方法
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取命名空间表名集合方法：返回指定命名空间中所有表的名称
    try { // 开始异常处理
      if (!tableMetadataContainerExists()) { // 如果表元数据容器不存在
        return Collections.emptySet(); // 返回空集合
      }
      String selectAllDatabaseContainer = // 构建查询语句，选择指定命名空间的所有表
          "SELECT * FROM " // 选择所有字段
              + TABLE_METADATA_CONTAINER // 从表元数据容器
              + " WHERE " // 条件
              + TABLE_METADATA_CONTAINER // 表元数据容器
              + ".id LIKE '" // ID字段匹配
              + namespace // 命名空间
              + ".%'"; // 后跟任意字符（表示属于该命名空间的表）
      return getTableMetadataContainer() // 获取表元数据容器
          .queryItems( // 执行查询
              selectAllDatabaseContainer, // 查询语句
              new CosmosQueryRequestOptions(), // 查询选项
              CosmosTableMetadata.class) // 结果类型
          .stream() // 转换为流
          .map(tableMetadata -> tableMetadata.getId().replaceFirst("^" + namespace + ".", "")) // 提取表名（移除命名空间前缀）
          .collect(Collectors.toSet()); // 收集为集合
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          String.format("Retrieving the container names of the %s database failed", namespace), e); // 格式化错误消息
    }
  }

  @Override // 覆盖接口方法
  public void addNewColumnToTable( // 向表添加新列方法：为指定表添加新列
      String namespace, String table, String columnName, DataType columnType) // 参数：命名空间、表名、列名、列类型
      throws ExecutionException { // 可能抛出执行异常
    try { // 开始异常处理
      TableMetadata currentTableMetadata = getTableMetadata(namespace, table); // 获取当前表元数据
      TableMetadata updatedTableMetadata = // 创建更新的表元数据，添加新列
          TableMetadata.newBuilder(currentTableMetadata).addColumn(columnName, columnType).build(); // 添加列名和类型
      upsertTableMetadata(namespace, table, updatedTableMetadata); // 更新表元数据
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Adding the new %s column to the %s container failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 列名和完整表名
          e); // 原始异常
    }
  }

  @Override // 覆盖接口方法
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表删除列方法：Cosmos DB不支持此操作
      throws ExecutionException { // 可能抛出执行异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.COSMOS_DROP_COLUMN_NOT_SUPPORTED.buildMessage()); // 构建错误消息
  }

  @Override // 覆盖接口方法
  public void renameColumn( // 重命名列方法：Cosmos DB不支持此操作
      String namespace, String table, String oldColumnName, String newColumnName) // 参数：命名空间、表名、旧列名、新列名
      throws ExecutionException { // 可能抛出执行异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.COSMOS_RENAME_COLUMN_NOT_SUPPORTED.buildMessage()); // 构建错误消息
  }

  @Override // 覆盖接口方法
  public void alterColumnType( // 修改列类型方法：Cosmos DB不支持此操作
      String namespace, String table, String columnName, DataType newColumnType) // 参数：命名空间、表名、列名、新列类型
      throws ExecutionException { // 可能抛出执行异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.COSMOS_ALTER_COLUMN_TYPE_NOT_SUPPORTED.buildMessage()); // 构建错误消息
  }

  @Override // 覆盖接口方法
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表方法：Cosmos DB不支持此操作
      throws ExecutionException { // 可能抛出执行异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.COSMOS_RENAME_TABLE_NOT_SUPPORTED.buildMessage()); // 构建错误消息
  }

  @Override // 覆盖接口方法
  public void importTable( // 导入表方法：Cosmos DB不支持此操作
      String namespace, // 命名空间
      String table, // 表名
      Map<String, String> options, // 配置选项
      Map<String, DataType> overrideColumnsType) { // 覆盖列类型映射
    throw new UnsupportedOperationException(CoreError.COSMOS_IMPORT_NOT_SUPPORTED.buildMessage()); // 抛出不支持操作异常
  }

  @Override // 覆盖接口方法
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称方法：返回系统中所有命名空间的名称
    try { // 开始异常处理
      if (!namespacesContainerExists()) { // 如果命名空间容器不存在
        return Collections.emptySet(); // 返回空集合
      }

      CosmosPagedIterable<CosmosNamespace> allNamespaces = // 查询所有命名空间
          getNamespacesContainer() // 获取命名空间容器
              .queryItems( // 执行查询
                  "SELECT * FROM container", // 选择所有字段
                  new CosmosQueryRequestOptions(), // 查询选项
                  CosmosNamespace.class); // 结果类型

      return allNamespaces.stream().map(CosmosNamespace::getId).collect(Collectors.toSet()); // 提取命名空间ID并收集为集合
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException("Retrieving the database names failed", e); // 抛出执行异常
    }
  }

  @Override // 覆盖接口方法
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级方法：将现有表的命名空间信息添加到命名空间容器中
    try { // 开始异常处理
      if (!tableMetadataContainerExists()) { // 如果表元数据容器不存在
        return; // 直接返回，无需升级
      }
      createMetadataDatabaseAndNamespaceContainerIfNotExists(); // 确保元数据数据库和命名空间容器存在

      // Upsert namespace of existing tables in the "namespaces" container
      getTableMetadataContainer() // 获取表元数据容器
          .queryItems( // 查询所有表元数据
              "SELECT container.id FROM container", // 选择ID字段
              new CosmosQueryRequestOptions(), // 查询选项
              CosmosTableMetadata.class) // 结果类型
          .stream() // 转换为流
          .map( // 提取命名空间名称
              tableMetadata -> // tableMetadata为表元数据
                  tableMetadata.getId().substring(0, tableMetadata.getId().indexOf('.'))) // 截取第一个点之前的部分作为命名空间
          .distinct() // 去重
          .forEach( // 遍历每个命名空间
              namespaceName -> // namespaceName为命名空间名称
                  getNamespacesContainer().upsertItem(new CosmosNamespace(namespaceName))); // 插入或更新命名空间项
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException("Upgrading the ScalarDB environment failed", e); // 抛出执行异常
    }
  }

  private void createMetadataDatabaseAndNamespaceContainerIfNotExists() { // 创建元数据数据库和命名空间容器方法：确保元数据基础设施存在
    if (containerExists(metadataDatabase, NAMESPACES_CONTAINER)) { // 如果命名空间容器已存在
      return; // 直接返回，不重复创建
    }

    ThroughputProperties manualThroughput = // 创建手动吞吐量属性
        ThroughputProperties.createManualThroughput(Integer.parseInt(DEFAULT_REQUEST_UNIT)); // 使用默认请求单位
    client.createDatabaseIfNotExists(metadataDatabase, manualThroughput); // 创建元数据数据库（如果不存在）
    client.getDatabase(metadataDatabase).createContainerIfNotExists(NAMESPACES_CONTAINER, "/id"); // 创建命名空间容器（如果不存在）

    // Insert the system namespace to the namespaces table
    getNamespacesContainer().createItem(new CosmosNamespace(metadataDatabase)); // 将元数据数据库本身作为命名空间插入
  }

  private CosmosContainer getNamespacesContainer() { // 获取命名空间容器方法：返回存储命名空间列表的Cosmos容器
    return client.getDatabase(metadataDatabase).getContainer(NAMESPACES_CONTAINER); // 获取元数据数据库中的命名空间容器
  }

  private boolean tableMetadataContainerExists() { // 检查表元数据容器是否存在方法
    return containerExists(metadataDatabase, TABLE_METADATA_CONTAINER); // 调用通用容器存在检查方法
  }

  private boolean namespacesContainerExists() { // 检查命名空间容器是否存在方法
    return containerExists(metadataDatabase, NAMESPACES_CONTAINER); // 调用通用容器存在检查方法
  }

  private boolean containerExists(String databaseId, String containerId) throws CosmosException { // 检查容器是否存在方法：通用的容器存在性检查
    try { // 开始异常处理
      client.getDatabase(databaseId).getContainer(containerId).read(); // 尝试读取容器
    } catch (RuntimeException e) { // 捕获运行时异常
      if (e instanceof CosmosException // 如果是Cosmos异常
          && ((CosmosException) e).getStatusCode() == CosmosErrorCode.NOT_FOUND.get()) { // 且状态码为404未找到
        return false; // 容器不存在，返回false
      }
      throw e; // 重新抛出其他异常
    }
    return true; // 容器存在，返回true
  }

  @Override // 覆盖接口方法
  public StorageInfo getStorageInfo(String namespace) { // 获取存储信息方法：返回Cosmos DB的存储特性信息
    return STORAGE_INFO; // 返回预定义的存储信息常量
  }

  @Override // 覆盖接口方法
  public void createVirtualTable( // 创建虚拟表方法：Cosmos DB不支持此操作
      String namespace, // 命名空间
      String table, // 表名
      String leftSourceNamespace, // 左源命名空间
      String leftSourceTable, // 左源表
      String rightSourceNamespace, // 右源命名空间
      String rightSourceTable, // 右源表
      VirtualTableJoinType joinType, // 连接类型
      Map<String, String> options) { // 配置选项
    throw new AssertionError("CommonDistributedStorageAdmin should not call this method"); // 抛出断言错误，表示不应调用此方法
  }

  @Override // 覆盖接口方法
  public Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table) { // 获取虚拟表信息方法：Cosmos DB不支持虚拟表
    // Virtual tables are not supported.
    return Optional.empty(); // 返回空的Optional对象
  }

  private Set<String> getRawTableNames(String namespace) { // 获取原始表名集合方法：从Cosmos DB直接读取指定数据库中的所有容器名称
    return client.getDatabase(namespace).readAllContainers().stream() // 读取所有容器并转换为流
        .map(CosmosContainerProperties::getId) // 提取容器ID（即表名）
        .collect(Collectors.toSet()); // 收集为集合
  }
}