package com.scalar.db.storage.cosmos;

import static com.scalar.db.util.ScalarDbUtils.getFullTableName;

import com.azure.cosmos.ConsistencyLevel;
import com.azure.cosmos.CosmosClient;
import com.azure.cosmos.CosmosClientBuilder;
import com.azure.cosmos.CosmosContainer;
import com.azure.cosmos.CosmosException;
import com.azure.cosmos.CosmosStoredProcedure;
import com.azure.cosmos.models.CosmosItemRequestOptions;
import com.azure.cosmos.models.CosmosQueryRequestOptions;
import com.azure.cosmos.models.PartitionKey;
import com.azure.cosmos.util.CosmosPagedIterable;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.util.AdminTestUtils;
import java.util.Properties;
import org.assertj.core.util.Sets;

public class CosmosAdminTestUtils extends AdminTestUtils { // Cosmos数据库管理测试工具类，继承自AdminTestUtils，用于集成测试中管理Cosmos DB的命名空间、表和元数据操作

  private final CosmosClient client; // Cosmos客户端实例，用于与Azure Cosmos DB服务进行交互，执行数据库操作
  private final String metadataDatabase; // 元数据存储的数据库名称，用于存储表结构、命名空间等元数据信息

  public CosmosAdminTestUtils(Properties properties) { // 构造函数，接收配置属性对象，初始化Cosmos客户端和元数据库名称
    super(properties); // 调用父类AdminTestUtils的构造函数，初始化基础配置
    CosmosConfig config = new CosmosConfig(new DatabaseConfig(properties)); // 使用配置属性创建CosmosConfig对象，封装Cosmos DB连接配置
    client =
        new CosmosClientBuilder() // 创建Cosmos客户端构建器，用于配置和构建CosmosClient实例
            .endpoint(config.getEndpoint()) // 设置Cosmos DB服务端点URL
            .key(config.getKey()) // 设置Cosmos DB访问密钥，用于身份验证
            .directMode() // 使用直接连接模式，提供更好的性能
            .consistencyLevel(ConsistencyLevel.STRONG) // 设置一致性级别为强一致性，确保读取操作总是返回最新写入的数据
            .buildClient(); // 构建并返回CosmosClient实例
    metadataDatabase = config.getMetadataDatabase(); // 从配置中获取元数据存储的数据库名称
  }

  @Override
  public void dropNamespacesTable() { // 重写父类方法，删除命名空间容器，清理测试环境中的命名空间数据
    client.getDatabase(metadataDatabase).getContainer(CosmosAdmin.NAMESPACES_CONTAINER).delete(); // 获取元数据库中的命名空间容器并执行删除操作
  }

  @Override
  public void dropMetadataTable() { // 重写父类方法，删除表元数据容器，清理测试环境中的表元数据
    dropTable(metadataDatabase, CosmosAdmin.TABLE_METADATA_CONTAINER); // 调用dropTable方法删除元数据库中的表元数据容器
  }

  @Override
  public void truncateNamespacesTable() { // 重写父类方法，清空命名空间容器中的所有数据，但保留容器本身
    CosmosContainer container =
        client.getDatabase(metadataDatabase).getContainer(CosmosAdmin.NAMESPACES_CONTAINER); // 获取元数据库中的命名空间容器对象

    container
        .queryItems("SELECT t.id FROM t", new CosmosQueryRequestOptions(), CosmosNamespace.class) // 执行查询获取所有命名空间记录的ID
        .forEach(
            namespace ->
                container.deleteItem( // 遍历每个命名空间记录并删除
                    namespace.getId(), // 使用命名空间ID作为项标识符
                    new PartitionKey(namespace.getId()), // 使用命名空间ID作为分区键
                    new CosmosItemRequestOptions())); // 使用默认的删除请求选项
  }

  @Override
  public void truncateMetadataTable() { // 重写父类方法，清空表元数据容器中的所有数据，但保留容器本身
    CosmosContainer container =
        client.getDatabase(metadataDatabase).getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER); // 获取元数据库中的表元数据容器对象

    CosmosPagedIterable<Record> records =
        container.queryItems("SELECT t.id FROM t", new CosmosQueryRequestOptions(), Record.class); // 执行查询获取所有表元数据记录的ID
    records.forEach(
        record ->
            container.deleteItem( // 遍历每个表元数据记录并删除
                record.getId(), new PartitionKey(record.getId()), new CosmosItemRequestOptions())); // 使用记录ID作为项标识符和分区键，使用默认删除选项
  }

  @Override
  public void corruptMetadata(String namespace, String table) { // 重写父类方法，损坏指定表的元数据，用于测试元数据损坏场景下的行为
    CosmosTableMetadata corruptedMetadata =
        CosmosTableMetadata.newBuilder() // 创建损坏的表元数据构建器
            .id(getFullTableName(namespace, table)) // 设置元数据ID为完整的表名（命名空间.表名）
            .partitionKeyNames(Sets.newLinkedHashSet("corrupted")) // 设置分区键名称为"corrupted"，故意设置错误的分区键以损坏元数据
            .build(); // 构建损坏的元数据对象

    CosmosContainer container =
        client.getDatabase(metadataDatabase).getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER); // 获取元数据库中的表元数据容器对象
    container.upsertItem(corruptedMetadata); // 使用upsert操作插入或更新损坏的元数据，覆盖原有正确元数据
  }

  @Override
  public void deleteMetadata(String namespace, String table) { // 重写父类方法，删除指定表的元数据记录
    String fullTableName = getFullTableName(namespace, table); // 获取完整的表名（命名空间.表名）
    CosmosContainer container =
        client.getDatabase(metadataDatabase).getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER); // 获取元数据库中的表元数据容器对象
    container.deleteItem(
        fullTableName, new PartitionKey(fullTableName), new CosmosItemRequestOptions()); // 使用完整表名作为项标识符和分区键，删除对应的元数据记录
  }

  /**
   * Retrieve the stored procedure for the given table
   *
   * @param namespace a namespace
   * @param table a table
   * @return the stored procedure
   */
  public CosmosStoredProcedure getTableStoredProcedure(String namespace, String table) { // 获取指定表的存储过程对象，用于执行批量操作等复杂逻辑
    return client
        .getDatabase(namespace) // 获取指定命名空间的数据库对象
        .getContainer(table) // 获取指定表的容器对象
        .getScripts() // 获取容器的脚本管理对象
        .getStoredProcedure(CosmosAdmin.STORED_PROCEDURE_FILE_NAME); // 根据存储过程文件名获取存储过程对象
  }

  @Override
  public void dropNamespace(String namespace) { // 重写父类方法，删除指定的命名空间及其所有数据
    client.getDatabase(namespace).delete(); // 获取指定命名空间的数据库对象并执行删除操作
  }

  @Override
  public boolean namespaceExists(String namespace) { // 重写父类方法，检查指定的命名空间是否存在
    try {
      client.getDatabase(namespace).read(); // 尝试读取指定命名空间的数据库信息
    } catch (CosmosException e) { // 捕获Cosmos异常
      if (e.getStatusCode() == CosmosErrorCode.NOT_FOUND.get()) { // 检查异常状态码是否为404（未找到）
        return false; // 如果是404错误，说明命名空间不存在，返回false
      }
      throw e; // 如果是其他异常，重新抛出
    }
    return true; // 如果成功读取，说明命名空间存在，返回true
  }

  @Override
  public boolean tableExists(String namespace, String table) { // 重写父类方法，检查指定的表是否存在
    try {
      client.getDatabase(namespace).getContainer(table).read(); // 尝试读取指定命名空间中指定表的容器信息
    } catch (CosmosException e) { // 捕获Cosmos异常
      if (e.getStatusCode() == CosmosErrorCode.NOT_FOUND.get()) { // 检查异常状态码是否为404（未找到）
        return false; // 如果是404错误，说明表不存在，返回false
      }
      throw e; // 如果是其他异常，重新抛出
    }
    return true; // 如果成功读取，说明表存在，返回true
  }

  @Override
  public void dropTable(String namespace, String table) { // 重写父类方法，删除指定命名空间中的指定表
    client.getDatabase(namespace).getContainer(table).delete(); // 获取指定命名空间中的指定表容器并执行删除操作
  }

  @Override
  public void close() { // 重写父类方法，关闭Cosmos客户端，释放资源
    client.close(); // 关闭Cosmos客户端连接，释放网络资源
  }
}
