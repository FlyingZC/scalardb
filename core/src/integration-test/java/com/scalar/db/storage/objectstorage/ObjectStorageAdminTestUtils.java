package com.scalar.db.storage.objectstorage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.util.AdminTestUtils;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

public class ObjectStorageAdminTestUtils extends AdminTestUtils { // ObjectStorage存储的测试工具类，继承自AdminTestUtils，用于在集成测试中管理对象存储的元数据和表结构操作
  private final ObjectStorageWrapper wrapper; // 对象存储的包装器实例，用于执行底层的对象存储操作（如get、put、delete、update等）
  private final String metadataNamespace; // 元数据所在的命名空间，用于存储表元数据和命名空间元数据的对象键前缀

  public ObjectStorageAdminTestUtils(Properties properties) { // 构造函数，接收配置属性并初始化对象存储相关的组件
    super(properties); // 调用父类AdminTestUtils的构造函数，传递配置属性
    ObjectStorageConfig objectStorageConfig = // 从配置属性中创建ObjectStorageConfig对象，包含对象存储的特定配置信息
        ObjectStorageUtils.getObjectStorageConfig(new DatabaseConfig(properties));
    wrapper = ObjectStorageWrapperFactory.create(objectStorageConfig); // 使用配置创建ObjectStorageWrapper实例，该实例封装了与对象存储服务的交互逻辑
    metadataNamespace = objectStorageConfig.getMetadataNamespace(); // 从配置中获取元数据命名空间，用于定位存储元数据的对象键
  }

  @Override
  public void dropNamespacesTable() { // 重写父类方法，用于删除命名空间表，但对象存储没有表的概念，因此此方法为空实现
    // Object Storage does not have a concept of table
  }

  @Override
  public void dropMetadataTable() { // 重写父类方法，用于删除元数据表，但对象存储没有表的概念，因此此方法为空实现
    // Object Storage does not have a concept of table
  }

  @Override
  public void truncateNamespacesTable() throws Exception { // 重写父类方法，用于清空命名空间表中所有数据，在对象存储中通过删除存储命名空间元数据的对象来实现
    try { // 尝试执行删除操作，捕获可能出现的异常
      wrapper.delete( // 调用对象存储包装器的delete方法删除指定对象
          ObjectStorageUtils.getObjectKey( // 构建对象的完整键，由元数据命名空间和命名空间元数据表名组成
              metadataNamespace, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE)); // 使用元数据命名空间和预定义的命名空间元数据表名构建对象键
    } catch (PreconditionFailedException e) { // 捕获前置条件失败异常，表示对象不存在或版本不匹配
      // The namespace metadata table object does not exist, so do nothing
    } // 如果命名空间元数据表对象不存在，则忽略异常，不做任何操作
  }

  @Override
  public void truncateMetadataTable() throws Exception { // 重写父类方法，用于清空元数据表中所有数据，在对象存储中通过删除存储表元数据的对象来实现
    try { // 尝试执行删除操作，捕获可能出现的异常
      wrapper.delete( // 调用对象存储包装器的delete方法删除指定对象
          ObjectStorageUtils.getObjectKey( // 构建对象的完整键，由元数据命名空间和表元数据表名组成
              metadataNamespace, ObjectStorageAdmin.TABLE_METADATA_TABLE)); // 使用元数据命名空间和预定义的表元数据表名构建对象键
    } catch (PreconditionFailedException e) { // 捕获前置条件失败异常，表示对象不存在或版本不匹配
      // The table metadata table object does not exist, so do nothing
    } // 如果表元数据表对象不存在，则忽略异常，不做任何操作
  }

  @Override
  public void corruptMetadata(String namespace, String table) throws Exception { // 重写父类方法，用于损坏指定表的元数据，在测试中模拟元数据损坏的场景
    String objectKey = // 构建表元数据对象的完整键
        ObjectStorageUtils.getObjectKey(metadataNamespace, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 使用元数据命名空间和表元数据表名构建对象键
    Optional<ObjectStorageWrapperResponse> response = wrapper.get(objectKey); // 从对象存储中获取表元数据对象，返回Optional包装的响应
    if (!response.isPresent()) { // 检查响应是否存在，如果不存在则表示表元数据对象不存在
      throw new IllegalArgumentException("The specified table metadata does not exist"); // 抛出非法参数异常，提示指定的表元数据不存在
    } // 如果响应存在，继续处理元数据
    Map<String, ObjectStorageTableMetadata> metadataTable = // 将获取的响应体反序列化为Map对象，键为表名，值为表元数据
        Serializer.deserialize( // 使用序列化器将字节数组反序列化为Java对象
            response.get().getPayload(), // 获取响应体中的字节数组负载
            new TypeReference<Map<String, ObjectStorageTableMetadata>>() {}); // 使用TypeReference指定反序列化的目标类型为Map<String, ObjectStorageTableMetadata>

    String tableMetadataKey = // 构建表元数据在Map中的键，由命名空间和表名通过分隔符连接而成
        String.join( // 使用指定的分隔符连接多个字符串
            String.valueOf(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER), namespace, table); // 将分隔符、命名空间和表名连接成完整的表元数据键
    metadataTable.put( // 将损坏的表元数据放入Map中，覆盖原有的表元数据
        tableMetadataKey, // 使用构建的表元数据键作为Map的键
        ObjectStorageTableMetadata.newBuilder() // 创建一个新的ObjectStorageTableMetadata构建器
            .partitionKeyNames(new LinkedHashSet<>(Collections.singletonList("corrupted"))) // 设置分区键名称为包含"corrupted"的集合，模拟损坏的元数据
            .build()); // 构建损坏的表元数据对象

    wrapper.update(objectKey, Serializer.serialize(metadataTable), response.get().getVersion()); // 使用乐观并发控制更新对象存储中的表元数据对象，传入对象键、序列化后的元数据和版本号
  }

  @Override
  public void deleteMetadata(String namespace, String table) throws Exception { // 重写父类方法，用于删除指定表的元数据，从表元数据Map中移除对应的条目
    String objectKey = // 构建表元数据对象的完整键
        ObjectStorageUtils.getObjectKey(metadataNamespace, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 使用元数据命名空间和表元数据表名构建对象键
    Optional<ObjectStorageWrapperResponse> response = wrapper.get(objectKey); // 从对象存储中获取表元数据对象，返回Optional包装的响应
    if (!response.isPresent()) { // 检查响应是否存在，如果不存在则表示表元数据对象不存在
      throw new IllegalArgumentException("The specified table metadata does not exist"); // 抛出非法参数异常，提示指定的表元数据不存在
    } // 如果响应存在，继续处理元数据
    Map<String, ObjectStorageTableMetadata> metadataTable = // 将获取的响应体反序列化为Map对象，键为表名，值为表元数据
        Serializer.deserialize( // 使用序列化器将字节数组反序列化为Java对象
            response.get().getPayload(), // 获取响应体中的字节数组负载
            new TypeReference<Map<String, ObjectStorageTableMetadata>>() {}); // 使用TypeReference指定反序列化的目标类型为Map<String, ObjectStorageTableMetadata>

    String tableMetadataKey = // 构建表元数据在Map中的键，由命名空间和表名通过分隔符连接而成
        String.join( // 使用指定的分隔符连接多个字符串
            String.valueOf(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER), namespace, table); // 将分隔符、命名空间和表名连接成完整的表元数据键
    metadataTable.remove(tableMetadataKey); // 从Map中移除指定表的元数据条目

    if (metadataTable.isEmpty()) { // 检查删除后Map是否为空，如果为空则表示没有其他表的元数据
      wrapper.delete(objectKey); // 删除整个表元数据对象，因为已经没有任何元数据需要存储
    } else { // 如果Map不为空，表示还有其他表的元数据需要保留
      wrapper.update(objectKey, Serializer.serialize(metadataTable), response.get().getVersion()); // 使用乐观并发控制更新对象存储中的表元数据对象，传入对象键、序列化后的元数据和版本号
    } // 根据Map是否为空选择删除整个对象或更新对象内容
  }

  @Override
  public void dropNamespace(String namespace) { // 重写父类方法，用于删除命名空间，但对象存储没有命名空间的概念，因此此方法为空实现
    // Object Storage does not have a concept of namespace
  }

  @Override
  public boolean namespaceExists(String namespace) { // 重写父类方法，用于检查命名空间是否存在，但对象存储没有命名空间的概念，因此始终返回true
    // Object Storage does not have a concept of namespace
    return true; // 始终返回true，表示命名空间存在，因为对象存储不使用命名空间概念
  }

  @Override
  public boolean tableExists(String namespace, String table) { // 重写父类方法，用于检查表是否存在，但对象存储没有表的概念，因此始终返回true
    // Object Storage does not have a concept of table
    return true; // 始终返回true，表示表存在，因为对象存储不使用表概念
  }

  @Override
  public void dropTable(String namespace, String table) { // 重写父类方法，用于删除表，但对象存储没有表的概念，因此此方法为空实现
    // Object Storage does not have a concept of table
  }

  @Override
  public void close() { // 重写父类方法，用于关闭资源，但对象存储包装器不需要显式关闭，因此此方法为空实现
    // Do nothing
  }
}