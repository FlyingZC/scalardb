package com.scalar.db.storage.cosmos;

import static com.google.common.base.Preconditions.checkNotNull;

import com.azure.cosmos.CosmosClient;
import com.azure.cosmos.CosmosContainer;
import com.scalar.db.api.Operation;
import com.scalar.db.common.TableMetadataManager;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;

/** A handler class for statements */
@ThreadSafe
public abstract class StatementHandler { // 语句处理器的抽象基类，负责处理Cosmos DB的各种操作语句，采用模板方法模式，为不同的操作类型（Put、Delete、Select等）提供统一的处理框架和基础设施
  protected final CosmosClient client; // Cosmos DB客户端实例，用于与Azure Cosmos DB服务进行通信，是不可变的成员变量，在构造函数中初始化
  protected final TableMetadataManager metadataManager; // 表元数据管理器，用于获取和管理表的元数据信息（如列定义、分区键等），是不可变的成员变量，在构造函数中初始化

  /**
   * Constructs a {@code StatementHandler} with the specified {@link CosmosClient}
   *
   * @param client {@code CosmosClient}
   * @param metadataManager {@code TableMetadataManager}
   */
  protected StatementHandler(CosmosClient client, TableMetadataManager metadataManager) { // 构造函数，初始化语句处理器，接收Cosmos客户端和元数据管理器作为参数
    this.client = checkNotNull(client); // 使用Preconditions.checkNotNull检查client参数不为null，若为null则抛出NullPointerException，确保client有效性
    this.metadataManager = checkNotNull(metadataManager); // 使用Preconditions.checkNotNull检查metadataManager参数不为null，若为null则抛出NullPointerException，确保metadataManager有效性
  }

  @Nonnull
  protected CosmosContainer getContainer(Operation operation) { // 根据操作对象获取对应的Cosmos容器，容器相当于关系数据库中的表，是Cosmos DB中数据存储的基本单元
    return client // 通过客户端获取数据库对象
        .getDatabase(operation.forNamespace().get()) // 从操作对象中获取命名空间（相当于数据库），并返回对应的Cosmos数据库对象
        .getContainer(operation.forTable().get()); // 从数据库对象中获取表名，并返回对应的Cosmos容器对象
  }
}
