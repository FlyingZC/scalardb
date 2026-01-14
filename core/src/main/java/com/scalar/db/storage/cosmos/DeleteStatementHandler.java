package com.scalar.db.storage.cosmos;

import com.azure.cosmos.CosmosClient;
import com.azure.cosmos.CosmosException;
import com.azure.cosmos.implementation.NotFoundException;
import com.azure.cosmos.models.CosmosItemRequestOptions;
import com.azure.cosmos.models.PartitionKey;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import javax.annotation.concurrent.ThreadSafe;

/**
 * A handler class for delete statements
 *
 * @author Yuji Ito
 */
@ThreadSafe
public class DeleteStatementHandler extends MutateStatementHandler { // Cosmos DB删除语句处理器，继承自MutateStatementHandler，负责处理ScalarDB的Delete操作到Cosmos DB的转换和执行，采用线程安全设计

  public DeleteStatementHandler(CosmosClient client, TableMetadataManager metadataManager) { // 构造函数，初始化Cosmos客户端和表元数据管理器，用于后续的删除操作
    super(client, metadataManager); // 调用父类MutateStatementHandler的构造函数，完成客户端和元数据管理器的初始化
  }

  @Override
  protected void execute(Mutation mutation) throws CosmosException, ExecutionException { // 执行删除操作的核心方法，根据是否有条件判断使用存储过程还是直接删除
    TableMetadata tableMetadata = metadataManager.getTableMetadata(mutation); // 从元数据管理器获取目标表的元数据信息，包含表结构、分区键、聚类键等
    if (mutation.getCondition().isPresent()) { // 检查删除操作是否带有条件判断（如PutIf、DeleteIf等条件操作）
      executeStoredProcedure(mutation, tableMetadata); // 如果有条件，调用存储过程执行删除，因为Cosmos DB需要原子性条件检查和删除
    } else { // 如果没有条件
      execute(mutation, tableMetadata); // 直接执行简单的删除操作，无需条件检查
    }
  }

  private void execute(Mutation mutation, TableMetadata tableMetadata) throws CosmosException { // 执行无条件删除操作的私有方法，通过直接删除Cosmos DB项实现
    CosmosMutation cosmosMutation = new CosmosMutation(mutation, tableMetadata); // 将ScalarDB的Delete操作转换为Cosmos DB的删除操作对象，封装了元数据和操作细节
    cosmosMutation.checkArgument(Delete.class); // 验证转换后的操作确实是Delete类型，确保类型安全

    if (cosmosMutation.isPrimaryKeySpecified()) { // 检查是否完整指定了主键（包括分区键和聚类键），这是直接删除的前提
      String id = cosmosMutation.getId(); // 获取Cosmos DB的项ID，由ScalarDB的主键值转换而来
      PartitionKey partitionKey = cosmosMutation.getCosmosPartitionKey(); // 获取Cosmos DB的分区键对象，用于定位数据所在的分区
      CosmosItemRequestOptions options = new CosmosItemRequestOptions(); // 创建删除请求选项对象，可以设置请求级别参数如一致性级别等

      try { // 尝试执行删除操作
        getContainer(mutation).deleteItem(id, partitionKey, options); // 通过容器对象直接删除指定ID和分区键的项，这是最高效的删除方式
      } catch (NotFoundException ignored) { // 捕获未找到异常
        // don't throw an exception if the item is not found // 如果项不存在则忽略异常，符合删除操作的幂等性要求
      }
    } else { // 如果没有完整指定主键（例如只指定了分区键但没有指定聚类键）
      // clustering key is not fully specified // 聚类键未完全指定，无法使用直接删除
      executeStoredProcedure(mutation, tableMetadata); // 改用存储过程执行删除，存储过程可以处理部分键匹配的删除操作
    }
  }
}
