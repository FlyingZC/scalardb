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
package com.scalar.db.storage.cosmos; // Cosmos存储实现的包声明

import static com.scalar.db.util.ScalarDbUtils.getFullTableName; // 导入获取完整表名的工具方法
import static org.assertj.core.api.Assertions.assertThat; // 导入断言工具类
import static org.assertj.core.api.Assertions.assertThatCode; // 导入代码执行断言工具类
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入异常抛出断言工具类
import static org.assertj.core.api.Assertions.catchThrowable; // 导入捕获异常的断言工具类
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的任意参数匹配器
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的任意字符串参数匹配器
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito的相等参数匹配器
import static org.mockito.ArgumentMatchers.refEq; // 导入Mockito的引用相等参数匹配器
import static org.mockito.Mockito.atLeastOnce; // 导入Mockito的至少一次验证方法
import static org.mockito.Mockito.doCallRealMethod; // 导入Mockito的调用真实方法配置
import static org.mockito.Mockito.mock; // 导入Mockito的模拟对象创建方法
import static org.mockito.Mockito.never; // 导入Mockito的从未调用验证方法
import static org.mockito.Mockito.times; // 导入Mockito的调用次数验证方法
import static org.mockito.Mockito.verify; // 导入Mockito的验证方法
import static org.mockito.Mockito.when; // 导入Mockito的行为配置方法

import com.azure.cosmos.CosmosClient; // 导入Azure Cosmos客户端类
import com.azure.cosmos.CosmosContainer; // 导入Azure Cosmos容器类
import com.azure.cosmos.CosmosDatabase; // 导入Azure Cosmos数据库类
import com.azure.cosmos.CosmosException; // 导入Azure Cosmos异常类
import com.azure.cosmos.CosmosScripts; // 导入Azure Cosmos脚本管理类
import com.azure.cosmos.CosmosStoredProcedure; // 导入Azure Cosmos存储过程类
import com.azure.cosmos.models.CompositePathSortOrder; // 导入复合路径排序顺序枚举
import com.azure.cosmos.models.CosmosContainerProperties; // 导入Azure Cosmos容器属性类
import com.azure.cosmos.models.CosmosContainerResponse; // 导入Azure Cosmos容器响应类
import com.azure.cosmos.models.CosmosItemRequestOptions; // 导入Azure Cosmos项请求选项类
import com.azure.cosmos.models.CosmosItemResponse; // 导入Azure Cosmos项响应类
import com.azure.cosmos.models.CosmosQueryRequestOptions; // 导入Azure Cosmos查询请求选项类
import com.azure.cosmos.models.CosmosStoredProcedureProperties; // 导入Azure Cosmos存储过程属性类
import com.azure.cosmos.models.IndexingPolicy; // 导入Azure Cosmos索引策略类
import com.azure.cosmos.models.PartitionKey; // 导入Azure Cosmos分区键类
import com.azure.cosmos.models.ThroughputProperties; // 导入Azure Cosmos吞吐量属性类
import com.azure.cosmos.util.CosmosPagedIterable; // 导入Azure Cosmos分页可迭代集合类
import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类
import com.google.common.collect.ImmutableSet; // 导入Google Guava的不可变Set类
import com.scalar.db.api.Scan.Ordering.Order; // 导入扫描排序顺序枚举
import com.scalar.db.api.TableMetadata; // 导入ScalarDB表元数据接口
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB存储执行异常类
import com.scalar.db.io.DataType; // 导入ScalarDB数据类型枚举
import java.util.Collections; // 导入Java集合工具类
import java.util.Iterator; // 导入Java迭代器接口
import java.util.Map; // 导入Java Map接口
import java.util.Set; // 导入Java Set接口
import java.util.function.Consumer; // 导入Java函数式消费者接口
import java.util.stream.Stream; // 导入Java流接口
import org.assertj.core.util.Sets; // 导入AssertJ的集合工具类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的每个测试方法前执行注解
import org.junit.jupiter.api.Test; // 导入JUnit5的测试方法注解
import org.mockito.ArgumentCaptor; // 导入Mockito的参数捕获器类
import org.mockito.ArgumentMatchers; // 导入Mockito的参数匹配器类
import org.mockito.Mock; // 导入Mockito的模拟对象注解
import org.mockito.Mockito; // 导入Mockito核心类
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类

public class CosmosAdminTest { // CosmosAdmin类的单元测试类,用于测试Cosmos DB管理功能的各种场景

  private static final String METADATA_DATABASE = "scalardb"; // 定义元数据数据库的常量名称

  @Mock private CosmosClient client; // 使用Mockito模拟的Cosmos客户端对象,用于测试
  @Mock private CosmosConfig config; // 使用Mockito模拟的Cosmos配置对象,用于测试
  @Mock private CosmosDatabase database; // 使用Mockito模拟的Cosmos数据库对象,用于测试
  @Mock private CosmosContainer container; // 使用Mockito模拟的Cosmos容器对象,用于测试
  @Mock private CosmosException notFoundException; // 使用Mockito模拟的未找到异常对象,用于测试
  private CosmosAdmin admin; // 被测试的CosmosAdmin实例

  @BeforeEach // 在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试设置方法,初始化测试环境和模拟对象
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解,并自动关闭资源

    // Arrange // 测试准备阶段标记(注释)
    when(config.getMetadataDatabase()).thenReturn(METADATA_DATABASE); // 配置模拟对象返回元数据数据库名称
    admin = new CosmosAdmin(client, config); // 创建被测试的CosmosAdmin实例

    when(notFoundException.getStatusCode()).thenReturn(CosmosErrorCode.NOT_FOUND.get()); // 配置模拟异常返回404状态码
  }

  @Test // 标记这是一个测试方法
  public void getTableMetadata_ShouldReturnCorrectTableMetadata() throws ExecutionException { // 测试获取表元数据功能应该返回正确的表元数据
    // Arrange // 测试准备阶段:设置测试数据和模拟对象行为
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "table"; // 定义测试用的表名称
    String fullName = getFullTableName(namespace, table); // 获取完整的表名(命名空间.表名)

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosItemResponse<CosmosTableMetadata> response = mock(CosmosItemResponse.class); // 模拟Cosmos项响应对象

    when(client.getDatabase(METADATA_DATABASE)).thenReturn(database); // 配置客户端返回元数据数据库
    when(database.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)).thenReturn(container); // 配置数据库返回表元数据容器
    when(container.readItem( // 配置容器读取项的行为
            anyString(), // 任意字符串参数(完整表名)
            any(PartitionKey.class), // 任意分区键参数
            ArgumentMatchers.<Class<CosmosTableMetadata>>any())) // 任意类类型参数(CosmosTableMetadata类)
        .thenReturn(response); // 返回模拟的响应对象
    Map<String, String> columnsMap = // 构建列名到数据类型的映射Map
        new ImmutableMap.Builder<String, String>() // 创建不可变Map构建器
            .put("c1", "int") // 添加列c1,类型为int
            .put("c2", "text") // 添加列c2,类型为text
            .put("c3", "bigint") // 添加列c3,类型为bigint
            .put("c4", "boolean") // 添加列c4,类型为boolean
            .put("c5", "blob") // 添加列c5,类型为blob
            .put("c6", "float") // 添加列c6,类型为float
            .put("c7", "double") // 添加列c7,类型为double
            .put("c8", "date") // 添加列c8,类型为date
            .put("c9", "time") // 添加列c9,类型为time
            .put("c10", "timestamp") // 添加列c10,类型为timestamp
            .put("c11", "timestamptz") // 添加列c11,类型为timestamptz
            .build(); // 构建不可变Map
    CosmosTableMetadata cosmosTableMetadata = // 构建Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata实例
            .partitionKeyNames(Sets.newLinkedHashSet("c1")) // 设置分区键为c1
            .clusteringKeyNames(Sets.newLinkedHashSet("c2", "c3")) // 设置聚类键为c2和c3
            .clusteringOrders(ImmutableMap.of("c2", "ASC", "c3", "DESC")) // 设置聚类键的排序顺序,c2升序,c3降序
            .secondaryIndexNames(ImmutableSet.of("c4", "c9")) // 设置二级索引为c4和c9
            .columns(columnsMap) // 设置列的元数据映射
            .build(); // 构建CosmosTableMetadata对象

    when(response.getItem()).thenReturn(cosmosTableMetadata); // 配置响应对象返回Cosmos表元数据

    // Act // 测试执行阶段:调用被测试的方法
    TableMetadata actual = admin.getTableMetadata(namespace, table); // 调用被测试的getTableMetadata方法获取表元数据

    // Assert // 测试断言阶段:验证结果是否符合预期
    assertThat(actual) // 断言实际返回的表元数据
        .isEqualTo( // 等于预期的表元数据
            TableMetadata.newBuilder() // 使用构建器模式创建预期的TableMetadata
                .addPartitionKey("c1") // 添加分区键c1
                .addClusteringKey("c2", Order.ASC) // 添加聚类键c2,排序为升序
                .addClusteringKey("c3", Order.DESC) // 添加聚类键c3,排序为降序
                .addSecondaryIndex("c4") // 添加二级索引c4
                .addSecondaryIndex("c9") // 添加二级索引c9
                .addColumn("c1", DataType.INT) // 添加列c1,数据类型为INT
                .addColumn("c2", DataType.TEXT) // 添加列c2,数据类型为TEXT
                .addColumn("c3", DataType.BIGINT) // 添加列c3,数据类型为BIGINT
                .addColumn("c4", DataType.BOOLEAN) // 添加列c4,数据类型为BOOLEAN
                .addColumn("c5", DataType.BLOB) // 添加列c5,数据类型为BLOB
                .addColumn("c6", DataType.FLOAT) // 添加列c6,数据类型为FLOAT
                .addColumn("c7", DataType.DOUBLE) // 添加列c7,数据类型为DOUBLE
                .addColumn("c8", DataType.DATE) // 添加列c8,数据类型为DATE
                .addColumn("c9", DataType.TIME) // 添加列c9,数据类型为TIME
                .addColumn("c10", DataType.TIMESTAMP) // 添加列c10,数据类型为TIMESTAMP
                .addColumn("c11", DataType.TIMESTAMPTZ) // 添加列c11,数据类型为TIMESTAMPTZ
                .build()); // 构建预期的TableMetadata对象

    verify(client).getDatabase(METADATA_DATABASE); // 验证客户端调用了getDatabase方法获取元数据数据库
    verify(database).getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER); // 验证数据库调用了getContainer方法获取表元数据容器
    verify(container).readItem(fullName, new PartitionKey(fullName), CosmosTableMetadata.class); // 验证容器调用了readItem方法读取表元数据项
    verify(response).getItem(); // 验证响应对象调用了getItem方法获取项内容
  }

  @Test // 标记这是一个测试方法
  public void createNamespace_WithCustomRuBelow4000_ShouldCreateDatabaseWithManualThroughput() // 测试创建命名空间时,如果自定义RU小于4000,应该创建手动吞吐量的数据库
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String throughput = "2000"; // 定义自定义吞吐量RU值为2000
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenThrow(notFoundException) // 第一次调用时抛出未找到异常
        .thenReturn(namespacesContainer); // 第二次调用时返回命名空间容器

    // Act // 测试执行阶段
    admin.createNamespace( // 调用被测试的createNamespace方法
        namespace, Collections.singletonMap(CosmosAdmin.REQUEST_UNIT, throughput)); // 传入命名空间和包含吞吐量配置的Map

    // Assert // 测试断言阶段
    verify(client) // 验证客户端调用了createDatabase方法
        .createDatabase( // 创建数据库
            eq(namespace), // 使用命名空间作为数据库名
            refEq(ThroughputProperties.createManualThroughput(Integer.parseInt(throughput)))); // 使用手动吞吐量属性,值为2000
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt(CosmosAdmin.DEFAULT_REQUEST_UNIT)))); // 使用默认的RU值400
    verify(client, times(4)).getDatabase(METADATA_DATABASE); // 验证客户端调用了4次getDatabase方法获取元数据数据库
    verify(metadataDatabase).createContainerIfNotExists(CosmosAdmin.NAMESPACES_CONTAINER, "/id"); // 验证元数据数据库调用了createContainerIfNotExists方法创建命名空间容器
    verify(namespacesContainer).createItem(new CosmosNamespace(METADATA_DATABASE)); // 验证命名空间容器调用了createItem方法创建元数据数据库命名空间项
    verify(namespacesContainer).createItem(new CosmosNamespace(namespace)); // 验证命名空间容器调用了createItem方法创建用户命名空间项
  }

  @Test // 标记这是一个测试方法
  public void createNamespace_WithCustomRuEqualTo4000_ShouldCreateDatabaseWithAutoscaledThroughput() // 测试创建命名空间时,如果自定义RU等于4000,应该创建自动扩展吞吐量的数据库
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String throughput = "4000"; // 定义自定义吞吐量RU值为4000
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenThrow(notFoundException) // 第一次调用时抛出未找到异常
        .thenReturn(namespacesContainer); // 第二次调用时返回命名空间容器

    // Act // 测试执行阶段
    admin.createNamespace( // 调用被测试的createNamespace方法
        namespace, Collections.singletonMap(CosmosAdmin.REQUEST_UNIT, throughput)); // 传入命名空间和包含吞吐量配置的Map

    // Assert // 测试断言阶段
    verify(client) // 验证客户端调用了createDatabase方法
        .createDatabase( // 创建数据库
            eq(namespace), // 使用命名空间作为数据库名
            refEq(ThroughputProperties.createAutoscaledThroughput(Integer.parseInt(throughput)))); // 使用自动扩展吞吐量属性,值为4000
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt(CosmosAdmin.DEFAULT_REQUEST_UNIT)))); // 使用默认的RU值400
    verify(client, times(4)).getDatabase(METADATA_DATABASE); // 验证客户端调用了4次getDatabase方法获取元数据数据库
    verify(metadataDatabase).createContainerIfNotExists(CosmosAdmin.NAMESPACES_CONTAINER, "/id"); // 验证元数据数据库调用了createContainerIfNotExists方法创建命名空间容器
    verify(namespacesContainer).createItem(new CosmosNamespace(METADATA_DATABASE)); // 验证命名空间容器调用了createItem方法创建元数据数据库命名空间项
    verify(namespacesContainer).createItem(new CosmosNamespace(namespace)); // 验证命名空间容器调用了createItem方法创建用户命名空间项
  }

  @Test // 标记这是一个测试方法
  public void // 测试方法名开始
      createNamespace_WithCustomRuEqualTo4000AndNoScaling_ShouldCreateDatabaseWithManualThroughput() // 测试创建命名空间时,如果自定义RU等于4000且禁用自动扩展,应该创建手动吞吐量的数据库
          throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String throughput = "4000"; // 定义自定义吞吐量RU值为4000
    String noScaling = "true"; // 定义禁用自动扩展标志为true
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenThrow(notFoundException) // 第一次调用时抛出未找到异常
        .thenReturn(namespacesContainer); // 第二次调用时返回命名空间容器

    // Act // 测试执行阶段
    admin.createNamespace( // 调用被测试的createNamespace方法
        namespace, // 传入命名空间
        ImmutableMap.of(CosmosAdmin.REQUEST_UNIT, throughput, CosmosAdmin.NO_SCALING, noScaling)); // 传入包含吞吐量和禁用自动扩展配置的不可变Map

    // Assert // 测试断言阶段
    verify(client) // 验证客户端调用了createDatabase方法
        .createDatabase( // 创建数据库
            eq(namespace), // 使用命名空间作为数据库名
            refEq(ThroughputProperties.createManualThroughput(Integer.parseInt(throughput)))); // 使用手动吞吐量属性,值为4000
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt(CosmosAdmin.DEFAULT_REQUEST_UNIT)))); // 使用默认的RU值400
    verify(client, times(4)).getDatabase(METADATA_DATABASE); // 验证客户端调用了4次getDatabase方法获取元数据数据库
    verify(metadataDatabase).createContainerIfNotExists(CosmosAdmin.NAMESPACES_CONTAINER, "/id"); // 验证元数据数据库调用了createContainerIfNotExists方法创建命名空间容器
    verify(namespacesContainer).createItem(new CosmosNamespace(METADATA_DATABASE)); // 验证命名空间容器调用了createItem方法创建元数据数据库命名空间项
    verify(namespacesContainer).createItem(new CosmosNamespace(namespace)); // 验证命名空间容器调用了createItem方法创建用户命名空间项
  }

  @Test // 标记这是一个测试方法
  public void createTable_ShouldCreateContainer() throws ExecutionException { // 测试创建表功能应该创建容器
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "sample_table"; // 定义测试用的表名称
    TableMetadata metadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata
            .addPartitionKey("c3") // 添加分区键c3
            .addClusteringKey("c1", Order.DESC) // 添加聚类键c1,排序为降序
            .addClusteringKey("c2", Order.ASC) // 添加聚类键c2,排序为升序
            .addColumn("c1", DataType.TEXT) // 添加列c1,数据类型为TEXT
            .addColumn("c2", DataType.BIGINT) // 添加列c2,数据类型为BIGINT
            .addColumn("c3", DataType.BOOLEAN) // 添加列c3,数据类型为BOOLEAN
            .addColumn("c4", DataType.BLOB) // 添加列c4,数据类型为BLOB
            .addColumn("c5", DataType.INT) // 添加列c5,数据类型为INT
            .addColumn("c6", DataType.DOUBLE) // 添加列c6,数据类型为DOUBLE
            .addColumn("c7", DataType.FLOAT) // 添加列c7,数据类型为FLOAT
            .addColumn("c8", DataType.DATE) // 添加列c8,数据类型为DATE
            .addColumn("c9", DataType.TIME) // 添加列c9,数据类型为TIME
            .addColumn("c10", DataType.TIMESTAMP) // 添加列c10,数据类型为TIMESTAMP
            .addColumn("c11", DataType.TIMESTAMPTZ) // 添加列c11,数据类型为TIMESTAMPTZ
            .addSecondaryIndex("c4") // 添加二级索引c4
            .build(); // 构建TableMetadata对象

    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器
    CosmosScripts cosmosScripts = Mockito.mock(CosmosScripts.class); // 模拟Cosmos脚本管理对象
    when(container.getScripts()).thenReturn(cosmosScripts); // 配置容器返回脚本管理对象

    // for metadata table and namespaces table // 为元数据表和命名空间表准备模拟对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenReturn(namespacesContainer); // 返回命名空间容器

    // Act // 测试执行阶段
    admin.createTable(namespace, table, metadata, Collections.emptyMap()); // 调用被测试的createTable方法

    // Assert // 测试断言阶段
    ArgumentCaptor<CosmosContainerProperties> containerPropertiesCaptor = // 创建容器属性参数捕获器
        ArgumentCaptor.forClass(CosmosContainerProperties.class); // 捕获CosmosContainerProperties类型的参数

    verify(database).createContainer(containerPropertiesCaptor.capture()); // 验证数据库调用了createContainer方法,并捕获容器属性参数
    assertThat(containerPropertiesCaptor.getValue().getId()).isEqualTo(table); // 断言捕获的容器属性的ID等于表名

    // check index related info // 检查索引相关信息
    IndexingPolicy indexingPolicy = containerPropertiesCaptor.getValue().getIndexingPolicy(); // 获取捕获的容器属性的索引策略
    assertThat(indexingPolicy.getIncludedPaths().size()).isEqualTo(1); // 断言索引策略的包含路径数量为1
    assertThat(indexingPolicy.getIncludedPaths().get(0).getPath()).isEqualTo("/values/c4/?"); // 断言第一个包含路径为c4列的值路径
    assertThat(indexingPolicy.getExcludedPaths().size()).isEqualTo(1); // 断言索引策略的排除路径数量为1
    assertThat(indexingPolicy.getExcludedPaths().get(0).getPath()).isEqualTo("/*"); // 断言第一个排除路径为所有路径
    assertThat(indexingPolicy.getCompositeIndexes().size()).isEqualTo(1); // 断言复合索引数量为1
    assertThat(indexingPolicy.getCompositeIndexes().get(0).size()).isEqualTo(3); // 断言第一个复合索引包含3个路径
    assertThat(indexingPolicy.getCompositeIndexes().get(0).get(0).getPath()) // 断言第一个复合索引的第一个路径
        .isEqualTo("/concatenatedPartitionKey"); // 等于连接分区键路径
    assertThat(indexingPolicy.getCompositeIndexes().get(0).get(0).getOrder()) // 断言第一个复合索引的第一个路径的排序顺序
        .isEqualTo(CompositePathSortOrder.ASCENDING); // 等于升序
    assertThat(indexingPolicy.getCompositeIndexes().get(0).get(1).getPath()) // 断言第一个复合索引的第二个路径
        .isEqualTo("/clusteringKey/c1"); // 等于聚类键c1的路径
    assertThat(indexingPolicy.getCompositeIndexes().get(0).get(1).getOrder()) // 断言第一个复合索引的第二个路径的排序顺序
        .isEqualTo(CompositePathSortOrder.DESCENDING); // 等于降序
    assertThat(indexingPolicy.getCompositeIndexes().get(0).get(2).getPath()) // 断言第一个复合索引的第三个路径
        .isEqualTo("/clusteringKey/c2"); // 等于聚类键c2的路径
    assertThat(indexingPolicy.getCompositeIndexes().get(0).get(2).getOrder()) // 断言第一个复合索引的第三个路径的排序顺序
        .isEqualTo(CompositePathSortOrder.ASCENDING); // 等于升序

    verify(cosmosScripts).createStoredProcedure(any(CosmosStoredProcedureProperties.class)); // 验证脚本管理对象调用了createStoredProcedure方法创建存储过程

    // for metadata table // 为元数据表进行验证
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt("400")))); // 使用RU值400
    verify(metadataDatabase).createContainerIfNotExists(containerPropertiesCaptor.capture()); // 验证元数据数据库调用了createContainerIfNotExists方法,并捕获容器属性参数
    assertThat(containerPropertiesCaptor.getValue().getId()) // 断言捕获的容器属性的ID
        .isEqualTo(CosmosAdmin.TABLE_METADATA_CONTAINER); // 等于表元数据容器名称
    assertThat(containerPropertiesCaptor.getValue().getPartitionKeyDefinition().getPaths()) // 断言捕获的容器属性的分区键定义路径
        .containsExactly("/id"); // 包含且仅包含"/id"路径
    CosmosTableMetadata cosmosTableMetadata = // 构建预期的Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c3")) // 设置分区键为c3
            .clusteringKeyNames(Sets.newLinkedHashSet("c1", "c2")) // 设置聚类键为c1和c2
            .clusteringOrders(ImmutableMap.of("c1", "DESC", "c2", "ASC")) // 设置聚类键的排序顺序,c1降序,c2升序
            .columns( // 设置列的元数据映射
                new ImmutableMap.Builder<String, String>() // 创建不可变Map构建器
                    .put("c1", "text") // 添加列c1,类型为text
                    .put("c2", "bigint") // 添加列c2,类型为bigint
                    .put("c3", "boolean") // 添加列c3,类型为boolean
                    .put("c4", "blob") // 添加列c4,类型为blob
                    .put("c5", "int") // 添加列c5,类型为int
                    .put("c6", "double") // 添加列c6,类型为double
                    .put("c7", "float") // 添加列c7,类型为float
                    .put("c8", "date") // 添加列c8,类型为date
                    .put("c9", "time") // 添加列c9,类型为time
                    .put("c10", "timestamp") // 添加列c10,类型为timestamp
                    .put("c11", "timestamptz") // 添加列c11,类型为timestamptz
                    .build()) // 构建不可变Map
            .secondaryIndexNames(ImmutableSet.of("c4")) // 设置二级索引为c4
            .build(); // 构建CosmosTableMetadata对象
    verify(metadataContainer).upsertItem(cosmosTableMetadata); // 验证元数据容器调用了upsertItem方法更新或插入表元数据
  }

  @Test // 标记这是一个测试方法
  public void createTable_WithoutClusteringKeys_ShouldCreateContainerWithCompositeIndex() // 测试创建表时,如果没有聚类键,应该创建带有复合索引的容器
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "sample_table"; // 定义测试用的表名称
    TableMetadata metadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata
            .addPartitionKey("c3") // 添加分区键c3
            .addColumn("c1", DataType.TEXT) // 添加列c1,数据类型为TEXT
            .addColumn("c2", DataType.BIGINT) // 添加列c2,数据类型为BIGINT
            .addColumn("c3", DataType.BOOLEAN) // 添加列c3,数据类型为BOOLEAN
            .addColumn("c4", DataType.BLOB) // 添加列c4,数据类型为BLOB
            .addColumn("c5", DataType.INT) // 添加列c5,数据类型为INT
            .addColumn("c6", DataType.DOUBLE) // 添加列c6,数据类型为DOUBLE
            .addColumn("c7", DataType.FLOAT) // 添加列c7,数据类型为FLOAT
            .addColumn("c8", DataType.DATE) // 添加列c8,数据类型为DATE
            .addColumn("c9", DataType.TIME) // 添加列c9,数据类型为TIME
            .addColumn("c10", DataType.TIMESTAMPTZ) // 添加列c10,数据类型为TIMESTAMPTZ
            .addSecondaryIndex("c4") // 添加二级索引c4
            .build(); // 构建TableMetadata对象

    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器
    CosmosScripts cosmosScripts = Mockito.mock(CosmosScripts.class); // 模拟Cosmos脚本管理对象
    when(container.getScripts()).thenReturn(cosmosScripts); // 配置容器返回脚本管理对象

    // for metadata table and namespaces table // 为元数据表和命名空间表准备模拟对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenReturn(namespacesContainer); // 返回命名空间容器

    // Act // 测试执行阶段
    admin.createTable(namespace, table, metadata, Collections.emptyMap()); // 调用被测试的createTable方法

    // Assert // 测试断言阶段
    ArgumentCaptor<CosmosContainerProperties> containerPropertiesCaptor = // 创建容器属性参数捕获器
        ArgumentCaptor.forClass(CosmosContainerProperties.class); // 捕获CosmosContainerProperties类型的参数

    verify(database).createContainer(containerPropertiesCaptor.capture()); // 验证数据库调用了createContainer方法,并捕获容器属性参数
    assertThat(containerPropertiesCaptor.getValue().getId()).isEqualTo(table); // 断言捕获的容器属性的ID等于表名

    // check index related info // 检查索引相关信息
    IndexingPolicy indexingPolicy = containerPropertiesCaptor.getValue().getIndexingPolicy(); // 获取捕获的容器属性的索引策略
    assertThat(indexingPolicy.getIncludedPaths().size()).isEqualTo(2); // 断言索引策略的包含路径数量为2
    assertThat(indexingPolicy.getIncludedPaths().get(0).getPath()) // 断言第一个包含路径
        .isEqualTo("/concatenatedPartitionKey/?"); // 等于连接分区键路径
    assertThat(indexingPolicy.getIncludedPaths().get(1).getPath()) // 断言第二个包含路径
        .isEqualTo("/values/c4/?"); // 等于c4列的值路径
    assertThat(indexingPolicy.getExcludedPaths().size()).isEqualTo(1); // 断言索引策略的排除路径数量为1
    assertThat(indexingPolicy.getExcludedPaths().get(0).getPath()).isEqualTo("/*"); // 断言第一个排除路径为所有路径
    assertThat(indexingPolicy.getCompositeIndexes()).isEmpty(); // 断言复合索引为空

    verify(cosmosScripts).createStoredProcedure(any(CosmosStoredProcedureProperties.class)); // 验证脚本管理对象调用了createStoredProcedure方法创建存储过程

    // for metadata table // 为元数据表进行验证
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt("400")))); // 使用RU值400
    verify(metadataDatabase).createContainerIfNotExists(containerPropertiesCaptor.capture()); // 验证元数据数据库调用了createContainerIfNotExists方法,并捕获容器属性参数
    assertThat(containerPropertiesCaptor.getValue().getId()) // 断言捕获的容器属性的ID
        .isEqualTo(CosmosAdmin.TABLE_METADATA_CONTAINER); // 等于表元数据容器名称
    assertThat(containerPropertiesCaptor.getValue().getPartitionKeyDefinition().getPaths()) // 断言捕获的容器属性的分区键定义路径
        .containsExactly("/id"); // 包含且仅包含"/id"路径
    CosmosTableMetadata cosmosTableMetadata = // 构建预期的Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c3")) // 设置分区键为c3
            .secondaryIndexNames(ImmutableSet.of("c4")) // 设置二级索引为c4
            .columns( // 设置列的元数据映射
                new ImmutableMap.Builder<String, String>() // 创建不可变Map构建器
                    .put("c1", "text") // 添加列c1,类型为text
                    .put("c2", "bigint") // 添加列c2,类型为bigint
                    .put("c3", "boolean") // 添加列c3,类型为boolean
                    .put("c4", "blob") // 添加列c4,类型为blob
                    .put("c5", "int") // 添加列c5,类型为int
                    .put("c6", "double") // 添加列c6,类型为double
                    .put("c7", "float") // 添加列c7,类型为float
                    .put("c8", "date") // 添加列c8,类型为date
                    .put("c9", "time") // 添加列c9,类型为time
                    .put("c10", "timestamptz") // 添加列c10,类型为timestamptz
                    .build()) // 构建不可变Map
            .build(); // 构建CosmosTableMetadata对象
    verify(metadataContainer).upsertItem(cosmosTableMetadata); // 验证元数据容器调用了upsertItem方法更新或插入表元数据
  }

  @Test // 标记这是一个测试方法
  public void createTable_WithBlobClusteringKey_ShouldThrowIllegalArgumentException() { // 测试创建表时,如果聚类键是BLOB类型,应该抛出非法参数异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "sample_table"; // 定义测试用的表名称
    TableMetadata metadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata
            .addPartitionKey("c3") // 添加分区键c3
            .addClusteringKey("c1") // 添加聚类键c1
            .addColumn("c1", DataType.BLOB) // 添加列c1,数据类型为BLOB(这是不合法的聚类键类型)
            .addColumn("c2", DataType.BIGINT) // 添加列c2,数据类型为BIGINT
            .addColumn("c3", DataType.BOOLEAN) // 添加列c3,数据类型为BOOLEAN
            .build(); // 构建TableMetadata对象

    // for namespaces table // 为命名空间表准备模拟对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenReturn(namespacesContainer); // 返回命名空间容器

    // Act Assert // 测试执行和断言阶段
    assertThatThrownBy(() -> admin.createTable(namespace, table, metadata)) // 断言调用createTable方法会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test // 标记这是一个测试方法
  public void dropTable_WithNoMetadataLeft_ShouldDropContainerAndDeleteTableMetadataContainer() // 测试删除表时,如果没有剩余的元数据,应该删除容器和表元数据容器
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "sample_table"; // 定义测试用的表名称

    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器

    // for metadata table // 为元数据表准备模拟对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<Object> queryResults = mock(CosmosPagedIterable.class); // 模拟分页可迭代集合对象
    when(metadataContainer.queryItems(anyString(), any(), eq(Object.class))) // 配置元数据容器查询项的行为
        .thenReturn(queryResults); // 返回模拟的分页可迭代集合
    when(queryResults.stream()).thenReturn(Stream.empty()); // 配置分页可迭代集合的流为空流(表示没有剩余的元数据)

    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenReturn(namespacesContainer); // 返回命名空间容器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosNamespace> pagedIterable = mock(CosmosPagedIterable.class); // 模拟Cosmos命名空间分页可迭代集合对象
    when(namespacesContainer.<CosmosNamespace>queryItems(anyString(), any(), any())) // 配置命名空间容器查询项的行为
        .thenReturn(pagedIterable); // 返回模拟的分页可迭代集合
    when(pagedIterable.stream()) // 配置分页可迭代集合的流
        .thenReturn( // 返回包含元数据数据库和用户命名空间的流
            Stream.of(new CosmosNamespace(METADATA_DATABASE), new CosmosNamespace(namespace)));

    // Act // 测试执行阶段
    admin.dropTable(namespace, table); // 调用被测试的dropTable方法

    // Assert // 测试断言阶段
    verify(container).delete(); // 验证容器调用了delete方法删除容器

    // for metadata table // 为元数据表进行验证
    verify(client, atLeastOnce()).getDatabase(METADATA_DATABASE); // 验证客户端至少调用了一次getDatabase方法获取元数据数据库
    verify(metadataDatabase, atLeastOnce()).getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER); // 验证元数据数据库至少调用了一次getContainer方法获取表元数据容器
    String fullTable = getFullTableName(namespace, table); // 获取完整表名
    verify(metadataContainer) // 验证元数据容器调用了deleteItem方法
        .deleteItem( // 删除项
            eq(fullTable), // 使用完整表名作为项ID
            eq(new PartitionKey(fullTable)), // 使用完整表名作为分区键
            refEq(new CosmosItemRequestOptions())); // 使用空的项请求选项
    verify(metadataContainer).delete(); // 验证元数据容器调用了delete方法删除容器
    verify(metadataDatabase, never()).delete(); // 验证元数据数据库从未调用delete方法(因为还有元数据数据库命名空间)
  }

  @Test // 标记这是一个测试方法
  public void dropTable_WithMetadataLeft_ShouldDropContainerAndOnlyDeleteMetadata() // 测试删除表时,如果还有剩余的元数据,应该删除容器但只删除元数据项
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "sample_table"; // 定义测试用的表名称

    when(client.getDatabase(anyString())).thenReturn(database); // 配置客户端返回任意字符串参数对应的数据库
    when(database.getContainer(anyString())).thenReturn(container); // 配置数据库返回任意字符串参数对应的容器

    // for metadata table // 为元数据表准备模拟对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<Object> queryResults = mock(CosmosPagedIterable.class); // 模拟分页可迭代集合对象
    when(metadataContainer.queryItems(anyString(), any(), eq(Object.class))) // 配置元数据容器查询项的行为
        .thenReturn(queryResults); // 返回模拟的分页可迭代集合
    when(queryResults.stream()).thenReturn(Stream.of(new CosmosTableMetadata())); // 配置分页可迭代集合的流包含一个表元数据对象(表示还有剩余的元数据)

    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenReturn(namespacesContainer); // 返回命名空间容器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosNamespace> pagedIterable = mock(CosmosPagedIterable.class); // 模拟Cosmos命名空间分页可迭代集合对象
    when(namespacesContainer.<CosmosNamespace>queryItems(anyString(), any(), any())) // 配置命名空间容器查询项的行为
        .thenReturn(pagedIterable); // 返回模拟的分页可迭代集合
    when(pagedIterable.stream()) // 配置分页可迭代集合的流
        .thenReturn( // 返回包含元数据数据库和用户命名空间的流
            Stream.of(new CosmosNamespace(METADATA_DATABASE), new CosmosNamespace(namespace)));

    // Act // 测试执行阶段
    admin.dropTable(namespace, table); // 调用被测试的dropTable方法

    // Assert // 测试断言阶段
    verify(container).delete(); // 验证容器调用了delete方法删除容器

    // for metadata table // 为元数据表进行验证
    verify(client, atLeastOnce()).getDatabase(METADATA_DATABASE); // 验证客户端至少调用了一次getDatabase方法获取元数据数据库
    verify(metadataDatabase, atLeastOnce()).getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER); // 验证元数据数据库至少调用了一次getContainer方法获取表元数据容器
    String fullTable = getFullTableName(namespace, table); // 获取完整表名
    verify(metadataContainer) // 验证元数据容器调用了deleteItem方法
        .deleteItem( // 删除项
            eq(fullTable), // 使用完整表名作为项ID
            eq(new PartitionKey(fullTable)), // 使用完整表名作为分区键
            refEq(new CosmosItemRequestOptions())); // 使用空的项请求选项
    verify(metadataContainer, never()).delete(); // 验证元数据容器从未调用delete方法(因为还有其他元数据)
    verify(metadataDatabase, never()).delete(); // 验证元数据数据库从未调用delete方法
  }

  @Test // 标记这是一个测试方法
  public void // 测试方法名开始
      dropNamespace_WithExistingDatabaseAndOnlyMetadataNamespaceLeft_ShouldDropDatabaseAndMetadataNamespace() // 测试删除命名空间时,如果数据库存在且只有元数据命名空间剩余,应该删除数据库和元数据命名空间
          throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(metadataDatabase.getContainer(anyString())).thenReturn(namespacesContainer); // 配置元数据数据库返回任意字符串参数对应的容器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosNamespace> pagedIterable = mock(CosmosPagedIterable.class); // 模拟Cosmos命名空间分页可迭代集合对象
    when(namespacesContainer.<CosmosNamespace>queryItems(anyString(), any(), any())) // 配置命名空间容器查询项的行为
        .thenReturn(pagedIterable); // 返回模拟的分页可迭代集合
    when(pagedIterable.stream()).thenReturn(Stream.of(new CosmosNamespace(METADATA_DATABASE))); // 配置分页可迭代集合的流只包含元数据数据库命名空间

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosContainerProperties> emptyContainerPagedIterable = // 模拟空的容器属性分页可迭代集合对象
        mock(CosmosPagedIterable.class); // 创建模拟对象
    when(emptyContainerPagedIterable.stream()).thenReturn(Stream.empty()); // 配置分页可迭代集合的流为空流(表示没有剩余的容器)
    when(database.readAllContainers()).thenReturn(emptyContainerPagedIterable); // 配置数据库读取所有容器返回空的分页可迭代集合

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosContainerProperties> containerPagedIterable = // 模拟容器属性分页可迭代集合对象
        mock(CosmosPagedIterable.class); // 创建模拟对象
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    Iterator<CosmosContainerProperties> iterator = mock(Iterator.class); // 模拟迭代器对象
    CosmosContainerProperties containerProperties = mock(CosmosContainerProperties.class); // 模拟容器属性对象
    when(containerProperties.getId()).thenReturn(CosmosAdmin.NAMESPACES_CONTAINER); // 配置容器属性返回命名空间容器ID
    when(iterator.hasNext()).thenReturn(true, false); // 配置迭代器第一次返回true,第二次返回false
    when(iterator.next()).thenReturn(containerProperties); // 配置迭代器返回容器属性对象
    when(containerPagedIterable.iterator()).thenReturn(iterator); // 配置分页可迭代集合返回迭代器
    when(metadataDatabase.readAllContainers()).thenReturn(containerPagedIterable); // 配置元数据数据库读取所有容器返回分页可迭代集合

    // Act // 测试执行阶段
    admin.dropNamespace(namespace); // 调用被测试的dropNamespace方法

    // Assert // 测试断言阶段
    verify(client, times(2)).getDatabase(namespace); // 验证客户端调用了2次getDatabase方法获取指定命名空间的数据库
    verify(database).delete(); // 验证数据库调用了delete方法删除数据库
    verify(client, times(3)).getDatabase(METADATA_DATABASE); // 验证客户端调用了3次getDatabase方法获取元数据数据库
    verify(metadataDatabase, times(2)).getContainer(CosmosAdmin.NAMESPACES_CONTAINER); // 验证元数据数据库调用了2次getContainer方法获取命名空间容器
    verify(namespacesContainer) // 验证命名空间容器调用了deleteItem方法
        .deleteItem( // 删除项
            eq(new CosmosNamespace(namespace)), // 使用命名空间对象作为项
            refEq(new CosmosItemRequestOptions())); // 使用空的项请求选项
    verify(metadataDatabase).delete(); // 验证元数据数据库调用了delete方法删除数据库
  }

  @Test // 标记这是一个测试方法
  public void dropNamespace_WithExistingDatabaseAndSomeNamespacesLeft_ShouldDropDatabase() // 测试删除命名空间时,如果数据库存在且还有一些命名空间剩余,应该只删除数据库
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(metadataDatabase.getContainer(anyString())).thenReturn(namespacesContainer); // 配置元数据数据库返回任意字符串参数对应的容器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosContainerProperties> emptyContainerPagedIterable = // 模拟空的容器属性分页可迭代集合对象
        mock(CosmosPagedIterable.class); // 创建模拟对象
    when(emptyContainerPagedIterable.stream()).thenReturn(Stream.empty()); // 配置分页可迭代集合的流为空流(表示没有剩余的容器)
    when(database.readAllContainers()).thenReturn(emptyContainerPagedIterable); // 配置数据库读取所有容器返回空的分页可迭代集合

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<Object> pagedIterable = mock(CosmosPagedIterable.class); // 模拟分页可迭代集合对象
    when(namespacesContainer.queryItems(anyString(), any(), any())).thenReturn(pagedIterable); // 配置命名空间容器查询项的行为返回分页可迭代集合
    when(pagedIterable.stream()) // 配置分页可迭代集合的流
        .thenReturn(Stream.of(mock(CosmosNamespace.class), mock(CosmosNamespace.class))); // 返回包含两个模拟命名空间对象的流(表示还有剩余的命名空间)

    // Act // 测试执行阶段
    admin.dropNamespace(namespace); // 调用被测试的dropNamespace方法

    // Assert // 测试断言阶段
    verify(client, times(2)).getDatabase(namespace); // 验证客户端调用了2次getDatabase方法获取指定命名空间的数据库
    verify(database).delete(); // 验证数据库调用了delete方法删除数据库
    verify(client, times(2)).getDatabase(METADATA_DATABASE); // 验证客户端调用了2次getDatabase方法获取元数据数据库
    verify(metadataDatabase, times(2)).getContainer(CosmosAdmin.NAMESPACES_CONTAINER); // 验证元数据数据库调用了2次getContainer方法获取命名空间容器
    verify(namespacesContainer) // 验证命名空间容器调用了deleteItem方法
        .deleteItem( // 删除项
            eq(new CosmosNamespace(namespace)), // 使用命名空间对象作为项
            refEq(new CosmosItemRequestOptions())); // 使用空的项请求选项
    verify(metadataDatabase, never()).delete(); // 验证元数据数据库从未调用delete方法(因为还有其他命名空间)
  }

  @Test // 标记这是一个测试方法
  public void dropNamespace_WithNonScalarDBTableLeft_ShouldThrowIllegalArgumentException() { // 测试删除命名空间时,如果还有非ScalarDB表剩余,应该抛出非法参数异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(metadataDatabase.getContainer(anyString())).thenReturn(namespacesContainer); // 配置元数据数据库返回任意字符串参数对应的容器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosContainerProperties> containerPagedIterable = // 模拟容器属性分页可迭代集合对象
        mock(CosmosPagedIterable.class); // 创建模拟对象
    when(containerPagedIterable.stream()) // 配置分页可迭代集合的流
        .thenReturn(Stream.of(mock(CosmosContainerProperties.class))); // 返回包含一个模拟容器属性对象的流(表示还有非ScalarDB表)
    when(database.readAllContainers()).thenReturn(containerPagedIterable); // 配置数据库读取所有容器返回分页可迭代集合

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<Object> pagedIterable = mock(CosmosPagedIterable.class); // 模拟分页可迭代集合对象
    when(namespacesContainer.queryItems(anyString(), any(), any())).thenReturn(pagedIterable); // 配置命名空间容器查询项的行为返回分页可迭代集合
    when(pagedIterable.stream()).thenReturn(Stream.empty()); // 配置分页可迭代集合的流为空流(表示没有剩余的命名空间)

    // Act Assert // 测试执行和断言阶段
    assertThatCode(() -> admin.dropNamespace(namespace)) // 断言调用dropNamespace方法会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test // 标记这是一个测试方法
  public void truncateTable_WithExistingRecords_ShouldDeleteAllRecords() throws ExecutionException { // 测试清空表时,如果存在记录,应该删除所有记录
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "sample_table"; // 定义测试用的表名称
    when(client.getDatabase(any())).thenReturn(database); // 配置客户端返回任意参数对应的数据库
    when(database.getContainer(any())).thenReturn(container); // 配置数据库返回任意参数对应的容器
    Record record1 = mock(Record.class); // 模拟记录对象record1
    Record record2 = mock(Record.class); // 模拟记录对象record2
    when(record1.getId()).thenReturn("id1"); // 配置record1返回ID为"id1"
    when(record1.getConcatenatedPartitionKey()).thenReturn("p1"); // 配置record1返回连接分区键为"p1"
    when(record2.getId()).thenReturn("id2"); // 配置record2返回ID为"id2"
    when(record2.getConcatenatedPartitionKey()).thenReturn("p2"); // 配置record2返回连接分区键为"p2"
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<Record> queryResults = mock(CosmosPagedIterable.class); // 模拟记录分页可迭代集合对象
    when(container.queryItems(anyString(), any(), eq(Record.class))).thenReturn(queryResults); // 配置容器查询项的行为返回记录分页可迭代集合
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    Iterator<Record> mockIterator = mock(Iterator.class); // 模拟记录迭代器对象
    doCallRealMethod().when(queryResults).forEach(ArgumentMatchers.<Consumer<Record>>any()); // 配置forEach方法调用真实方法
    when(queryResults.iterator()).thenReturn(mockIterator); // 配置分页可迭代集合返回迭代器
    when(mockIterator.hasNext()).thenReturn(true, true, false); // 配置迭代器第一次返回true,第二次返回true,第三次返回false
    when(mockIterator.next()).thenReturn(record1, record2); // 配置迭代器第一次返回record1,第二次返回record2

    // Act // 测试执行阶段
    admin.truncateTable(namespace, table); // 调用被测试的truncateTable方法

    // Assert // 测试断言阶段
    verify(container) // 验证容器调用了queryItems方法
        .queryItems( // 查询项
            eq("SELECT t.id, t.concatenatedPartitionKey FROM " + "t"), // 使用SQL查询语句选择ID和连接分区键
            any(CosmosQueryRequestOptions.class), // 使用任意查询请求选项
            eq(Record.class)); // 查询结果类型为Record类
    verify(container) // 验证容器调用了deleteItem方法删除record1
        .deleteItem(eq("id1"), refEq(new PartitionKey("p1")), any(CosmosItemRequestOptions.class)); // 使用ID为"id1",分区键为"p1"
    verify(container) // 验证容器调用了deleteItem方法删除record2
        .deleteItem(eq("id2"), refEq(new PartitionKey("p2")), any(CosmosItemRequestOptions.class)); // 使用ID为"id2",分区键为"p2"
  }

  @Test // 标记这是一个测试方法
  public void getNamespaceTableNames_ShouldGetTableNamesProperly() throws ExecutionException { // 测试获取命名空间表名功能应该正确获取表名
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称

    CosmosTableMetadata t1 = // 构建表元数据t1
        CosmosTableMetadata.newBuilder().id(getFullTableName(namespace, "t1")).build(); // ID为"ns.t1"
    CosmosTableMetadata t2 = // 构建表元数据t2
        CosmosTableMetadata.newBuilder().id(getFullTableName(namespace, "t2")).build(); // ID为"ns.t2"

    when(client.getDatabase(METADATA_DATABASE)).thenReturn(database); // 配置客户端返回元数据数据库
    when(database.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)).thenReturn(container); // 配置数据库返回表元数据容器
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosTableMetadata> queryResults = mock(CosmosPagedIterable.class); // 模拟表元数据分页可迭代集合对象
    when(container.queryItems(anyString(), any(), eq(CosmosTableMetadata.class))) // 配置容器查询项的行为
        .thenReturn(queryResults); // 返回表元数据分页可迭代集合
    when(queryResults.stream()).thenReturn(Stream.of(t1, t2)); // 配置分页可迭代集合的流包含t1和t2

    // Act // 测试执行阶段
    Set<String> actualTableNames = admin.getNamespaceTableNames(namespace); // 调用被测试的getNamespaceTableNames方法获取表名集合

    // Assert // 测试断言阶段
    assertThat(actualTableNames).containsExactly("t1", "t2"); // 断言实际表名集合包含且仅包含"t1"和"t2"
    verify(client, atLeastOnce()).getDatabase(METADATA_DATABASE); // 验证客户端至少调用了一次getDatabase方法获取元数据数据库
    verify(database, atLeastOnce()).getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER); // 验证数据库至少调用了一次getContainer方法获取表元数据容器
    verify(container) // 验证容器调用了queryItems方法
        .queryItems( // 查询项
            eq("SELECT * FROM metadata WHERE metadata.id LIKE 'ns.%'"), // 使用SQL查询语句选择ID以"ns."开头的元数据
            any(CosmosQueryRequestOptions.class), // 使用任意查询请求选项
            eq(CosmosTableMetadata.class)); // 查询结果类型为CosmosTableMetadata类
  }

  @Test // 标记这是一个测试方法
  public void createIndex_ShouldCreateIndexProperly() throws ExecutionException { // 测试创建索引功能应该正确创建索引
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "sample_table"; // 定义测试用的表名称

    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    CosmosContainerResponse response = mock(CosmosContainerResponse.class); // 模拟容器响应对象
    when(database.createContainerIfNotExists(table, "/concatenatedPartitionKey")) // 配置数据库创建容器(如果不存在)
        .thenReturn(response); // 返回容器响应
    CosmosContainerProperties properties = mock(CosmosContainerProperties.class); // 模拟容器属性对象
    when(response.getProperties()).thenReturn(properties); // 配置容器响应返回容器属性
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器

    // for metadata table // 为元数据表准备模拟对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosItemResponse<CosmosTableMetadata> itemResponse = mock(CosmosItemResponse.class); // 模拟项响应对象
    when(metadataContainer.readItem( // 配置元数据容器读取项的行为
            anyString(), // 任意字符串参数(完整表名)
            any(PartitionKey.class), // 任意分区键参数
            ArgumentMatchers.<Class<CosmosTableMetadata>>any())) // 任意类类型参数(CosmosTableMetadata类)
        .thenReturn(itemResponse); // 返回项响应

    CosmosTableMetadata cosmosTableMetadata = // 构建Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c1")) // 设置分区键为c1
            .secondaryIndexNames(ImmutableSet.of("c2")) // 设置二级索引为c2
            .columns(ImmutableMap.of("c1", "int", "c2", "text", "c3", "bigint")) // 设置列的元数据映射
            .build(); // 构建CosmosTableMetadata对象
    when(itemResponse.getItem()).thenReturn(cosmosTableMetadata); // 配置项响应返回Cosmos表元数据

    // Act // 测试执行阶段
    admin.createIndex(namespace, table, "c3"); // 调用被测试的createIndex方法为c3列创建索引

    // Assert // 测试断言阶段
    verify(database).createContainerIfNotExists(table, "/concatenatedPartitionKey"); // 验证数据库调用了createContainerIfNotExists方法

    ArgumentCaptor<IndexingPolicy> indexingPolicyCaptor = // 创建索引策略参数捕获器
        ArgumentCaptor.forClass(IndexingPolicy.class); // 捕获IndexingPolicy类型的参数
    verify(properties).setIndexingPolicy(indexingPolicyCaptor.capture()); // 验证容器属性调用了setIndexingPolicy方法,并捕获索引策略参数
    IndexingPolicy indexingPolicy = indexingPolicyCaptor.getValue(); // 获取捕获的索引策略
    assertThat(indexingPolicy.getIncludedPaths().size()).isEqualTo(3); // 断言索引策略的包含路径数量为3
    assertThat(indexingPolicy.getIncludedPaths().get(0).getPath()) // 断言第一个包含路径
        .isEqualTo("/concatenatedPartitionKey/?"); // 等于连接分区键路径
    assertThat(indexingPolicy.getIncludedPaths().get(1).getPath()) // 断言第二个包含路径
        .isEqualTo("/values/c3/?"); // 等于c3列的值路径
    assertThat(indexingPolicy.getIncludedPaths().get(2).getPath()) // 断言第三个包含路径
        .isEqualTo("/values/c2/?"); // 等于c2列的值路径
    assertThat(indexingPolicy.getExcludedPaths().size()).isEqualTo(1); // 断言索引策略的排除路径数量为1
    assertThat(indexingPolicy.getExcludedPaths().get(0).getPath()).isEqualTo("/*"); // 断言第一个排除路径为所有路径
    assertThat(indexingPolicy.getCompositeIndexes()).isEmpty(); // 断言复合索引为空

    verify(container).replace(properties); // 验证容器调用了replace方法替换容器属性

    // for metadata table // 为元数据表进行验证
    CosmosTableMetadata expected = // 构建预期的Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c1")) // 设置分区键为c1
            .secondaryIndexNames(ImmutableSet.of("c2", "c3")) // 设置二级索引为c2和c3
            .columns(ImmutableMap.of("c1", "int", "c2", "text", "c3", "bigint")) // 设置列的元数据映射
            .build(); // 构建CosmosTableMetadata对象
    verify(metadataContainer).upsertItem(expected); // 验证元数据容器调用了upsertItem方法更新或插入表元数据
  }

  @Test // 标记这是一个测试方法
  public void dropIndex_ShouldDropIndexProperly() throws ExecutionException { // 测试删除索引功能应该正确删除索引
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "sample_table"; // 定义测试用的表名称

    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    CosmosContainerResponse response = mock(CosmosContainerResponse.class); // 模拟容器响应对象
    when(database.createContainerIfNotExists(table, "/concatenatedPartitionKey")) // 配置数据库创建容器(如果不存在)
        .thenReturn(response); // 返回容器响应
    CosmosContainerProperties properties = mock(CosmosContainerProperties.class); // 模拟容器属性对象
    when(response.getProperties()).thenReturn(properties); // 配置容器响应返回容器属性
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器

    // for metadata table // 为元数据表准备模拟对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosItemResponse<CosmosTableMetadata> itemResponse = mock(CosmosItemResponse.class); // 模拟项响应对象
    when(metadataContainer.readItem( // 配置元数据容器读取项的行为
            anyString(), // 任意字符串参数(完整表名)
            any(PartitionKey.class), // 任意分区键参数
            ArgumentMatchers.<Class<CosmosTableMetadata>>any())) // 任意类类型参数(CosmosTableMetadata类)
        .thenReturn(itemResponse); // 返回项响应

    CosmosTableMetadata cosmosTableMetadata = // 构建Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c1")) // 设置分区键为c1
            .secondaryIndexNames(ImmutableSet.of("c2", "c3")) // 设置二级索引为c2和c3
            .columns(ImmutableMap.of("c1", "int", "c2", "text", "c3", "bigint")) // 设置列的元数据映射
            .build(); // 构建CosmosTableMetadata对象
    when(itemResponse.getItem()).thenReturn(cosmosTableMetadata); // 配置项响应返回Cosmos表元数据

    // Act // 测试执行阶段
    admin.dropIndex(namespace, table, "c2"); // 调用被测试的dropIndex方法删除c2列的索引

    // Assert // 测试断言阶段
    verify(database).createContainerIfNotExists(table, "/concatenatedPartitionKey"); // 验证数据库调用了createContainerIfNotExists方法

    ArgumentCaptor<IndexingPolicy> indexingPolicyCaptor = // 创建索引策略参数捕获器
        ArgumentCaptor.forClass(IndexingPolicy.class); // 捕获IndexingPolicy类型的参数
    verify(properties).setIndexingPolicy(indexingPolicyCaptor.capture()); // 验证容器属性调用了setIndexingPolicy方法,并捕获索引策略参数
    IndexingPolicy indexingPolicy = indexingPolicyCaptor.getValue(); // 获取捕获的索引策略
    assertThat(indexingPolicy.getIncludedPaths().size()).isEqualTo(2); // 断言索引策略的包含路径数量为2
    assertThat(indexingPolicy.getIncludedPaths().get(0).getPath()) // 断言第一个包含路径
        .isEqualTo("/concatenatedPartitionKey/?"); // 等于连接分区键路径
    assertThat(indexingPolicy.getIncludedPaths().get(1).getPath()) // 断言第二个包含路径
        .isEqualTo("/values/c3/?"); // 等于c3列的值路径
    assertThat(indexingPolicy.getExcludedPaths().size()).isEqualTo(1); // 断言索引策略的排除路径数量为1
    assertThat(indexingPolicy.getExcludedPaths().get(0).getPath()).isEqualTo("/*"); // 断言第一个排除路径为所有路径
    assertThat(indexingPolicy.getCompositeIndexes()).isEmpty(); // 断言复合索引为空

    verify(container).replace(properties); // 验证容器调用了replace方法替换容器属性

    // for metadata table // 为元数据表进行验证
    CosmosTableMetadata expected = // 构建预期的Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c1")) // 设置分区键为c1
            .secondaryIndexNames(ImmutableSet.of("c3")) // 设置二级索引为c3(删除了c2)
            .columns(ImmutableMap.of("c1", "int", "c2", "text", "c3", "bigint")) // 设置列的元数据映射
            .build(); // 构建CosmosTableMetadata对象
    verify(metadataContainer).upsertItem(expected); // 验证元数据容器调用了upsertItem方法更新或插入表元数据
  }

  @Test // 标记这是一个测试方法
  public void repairTable_withStoredProcedure_ShouldNotAddStoredProcedure() // 测试修复表时,如果存储过程已存在,不应该添加存储过程
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "tbl"; // 定义测试用的表名称
    TableMetadata tableMetadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata
            .addColumn("c1", DataType.INT) // 添加列c1,数据类型为INT
            .addColumn("c2", DataType.TEXT) // 添加列c2,数据类型为TEXT
            .addColumn("c3", DataType.BIGINT) // 添加列c3,数据类型为BIGINT
            .addPartitionKey("c1") // 添加分区键c1
            .build(); // 构建TableMetadata对象
    CosmosTableMetadata cosmosTableMetadata = // 构建Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c1")) // 设置分区键为c1
            .columns(ImmutableMap.of("c1", "int", "c2", "text", "c3", "bigint")) // 设置列的元数据映射
            .build(); // 构建CosmosTableMetadata对象

    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器

    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器

    CosmosScripts scripts = mock(CosmosScripts.class); // 模拟脚本管理对象
    when(container.getScripts()).thenReturn(scripts); // 配置容器返回脚本管理对象
    CosmosStoredProcedure storedProcedure = mock(CosmosStoredProcedure.class); // 模拟存储过程对象
    when(scripts.getStoredProcedure(CosmosAdmin.STORED_PROCEDURE_FILE_NAME)) // 配置脚本管理获取存储过程
        .thenReturn(storedProcedure); // 返回存储过程对象

    // Existing container properties // 现有容器属性
    CosmosContainerResponse response = mock(CosmosContainerResponse.class); // 模拟容器响应对象
    when(database.createContainerIfNotExists(table, "/concatenatedPartitionKey")) // 配置数据库创建容器(如果不存在)
        .thenReturn(response); // 返回容器响应
    CosmosContainerProperties properties = mock(CosmosContainerProperties.class); // 模拟容器属性对象
    when(response.getProperties()).thenReturn(properties); // 配置容器响应返回容器属性

    // Act Assert // 测试执行和断言阶段
    admin.repairTable(namespace, table, tableMetadata, Collections.emptyMap()); // 调用被测试的repairTable方法

    // Assert // 测试断言阶段
    verify(client).createDatabaseIfNotExists(eq(METADATA_DATABASE), any()); // 验证客户端调用了createDatabaseIfNotExists方法

    verify(metadataDatabase).createContainerIfNotExists(any()); // 验证元数据数据库调用了createContainerIfNotExists方法
    verify(metadataContainer).upsertItem(cosmosTableMetadata); // 验证元数据容器调用了upsertItem方法更新或插入表元数据
    verify(storedProcedure).read(); // 验证存储过程调用了read方法读取存储过程
  }

  @Test // 标记这是一个测试方法
  public void repairTable_withoutStoredProcedure_ShouldCreateStoredProcedure() // 测试修复表时,如果存储过程不存在,应该创建存储过程
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "tbl"; // 定义测试用的表名称
    TableMetadata tableMetadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata
            .addColumn("c1", DataType.INT) // 添加列c1,数据类型为INT
            .addColumn("c2", DataType.TEXT) // 添加列c2,数据类型为TEXT
            .addColumn("c3", DataType.BIGINT) // 添加列c3,数据类型为BIGINT
            .addPartitionKey("c1") // 添加分区键c1
            .build(); // 构建TableMetadata对象
    CosmosTableMetadata cosmosTableMetadata = // 构建Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c1")) // 设置分区键为c1
            .columns(ImmutableMap.of("c1", "int", "c2", "text", "c3", "bigint")) // 设置列的元数据映射
            .build(); // 构建CosmosTableMetadata对象
    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器

    // Metadata container // 元数据容器
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器

    // Missing stored procedure // 缺失的存储过程
    CosmosScripts scripts = mock(CosmosScripts.class); // 模拟脚本管理对象
    when(container.getScripts()).thenReturn(scripts); // 配置容器返回脚本管理对象
    CosmosStoredProcedure storedProcedure = mock(CosmosStoredProcedure.class); // 模拟存储过程对象
    CosmosException cosmosException = mock(CosmosException.class); // 模拟Cosmos异常对象
    when(scripts.getStoredProcedure(CosmosAdmin.STORED_PROCEDURE_FILE_NAME)) // 配置脚本管理获取存储过程
        .thenReturn(storedProcedure); // 返回存储过程对象
    when(cosmosException.getStatusCode()).thenReturn(404); // 配置Cosmos异常返回404状态码
    when(storedProcedure.read()).thenThrow(cosmosException); // 配置存储过程读取时抛出Cosmos异常(存储过程不存在)

    // Existing container properties // 现有容器属性
    CosmosContainerResponse response = mock(CosmosContainerResponse.class); // 模拟容器响应对象
    when(database.createContainerIfNotExists(table, "/concatenatedPartitionKey")) // 配置数据库创建容器(如果不存在)
        .thenReturn(response); // 返回容器响应
    CosmosContainerProperties properties = mock(CosmosContainerProperties.class); // 模拟容器属性对象
    when(response.getProperties()).thenReturn(properties); // 配置容器响应返回容器属性

    // Act // 测试执行阶段
    admin.repairTable(namespace, table, tableMetadata, Collections.emptyMap()); // 调用被测试的repairTable方法

    // Assert // 测试断言阶段
    verify(client).createDatabaseIfNotExists(eq(METADATA_DATABASE), any()); // 验证客户端调用了createDatabaseIfNotExists方法

    verify(metadataDatabase).createContainerIfNotExists(any()); // 验证元数据数据库调用了createContainerIfNotExists方法
    verify(metadataContainer).upsertItem(cosmosTableMetadata); // 验证元数据容器调用了upsertItem方法更新或插入表元数据
    verify(storedProcedure).read(); // 验证存储过程调用了read方法读取存储过程
    verify(scripts).createStoredProcedure(any()); // 验证脚本管理调用了createStoredProcedure方法创建存储过程
  }

  @Test // 标记这是一个测试方法
  public void repairTable_ShouldCreateTableIfNotExistsAndUpsertMetadata() // 测试修复表功能应该创建表(如果不存在)并更新或插入元数据
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "tbl"; // 定义测试用的表名称
    TableMetadata tableMetadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata
            .addColumn("c1", DataType.INT) // 添加列c1,数据类型为INT
            .addColumn("c2", DataType.TEXT) // 添加列c2,数据类型为TEXT
            .addColumn("c3", DataType.BIGINT) // 添加列c3,数据类型为BIGINT
            .addPartitionKey("c1") // 添加分区键c1
            .addSecondaryIndex("c3") // 添加二级索引c3
            .build(); // 构建TableMetadata对象
    CosmosTableMetadata cosmosTableMetadata = // 构建Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(getFullTableName(namespace, table)) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet("c1")) // 设置分区键为c1
            .columns(ImmutableMap.of("c1", "int", "c2", "text", "c3", "bigint")) // 设置列的元数据映射
            .secondaryIndexNames(ImmutableSet.of("c3")) // 设置二级索引为c3
            .build(); // 构建CosmosTableMetadata对象
    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器

    // Metadata container // 元数据容器
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器

    // Missing stored procedure // 缺失的存储过程
    CosmosScripts scripts = mock(CosmosScripts.class); // 模拟脚本管理对象
    when(container.getScripts()).thenReturn(scripts); // 配置容器返回脚本管理对象
    CosmosStoredProcedure storedProcedure = mock(CosmosStoredProcedure.class); // 模拟存储过程对象
    CosmosException cosmosException = mock(CosmosException.class); // 模拟Cosmos异常对象
    when(scripts.getStoredProcedure(CosmosAdmin.STORED_PROCEDURE_FILE_NAME)) // 配置脚本管理获取存储过程
        .thenReturn(storedProcedure); // 返回存储过程对象
    when(cosmosException.getStatusCode()).thenReturn(404); // 配置Cosmos异常返回404状态码
    when(storedProcedure.read()).thenThrow(cosmosException); // 配置存储过程读取时抛出Cosmos异常(存储过程不存在)

    // Existing container properties // 现有容器属性
    CosmosContainerResponse response = mock(CosmosContainerResponse.class); // 模拟容器响应对象
    when(database.createContainerIfNotExists(table, "/concatenatedPartitionKey")) // 配置数据库创建容器(如果不存在)
        .thenReturn(response); // 返回容器响应
    CosmosContainerProperties properties = mock(CosmosContainerProperties.class); // 模拟容器属性对象
    when(response.getProperties()).thenReturn(properties); // 配置容器响应返回容器属性

    // Act // 测试执行阶段
    admin.repairTable(namespace, table, tableMetadata, Collections.emptyMap()); // 调用被测试的repairTable方法

    // Assert // 测试断言阶段
    ArgumentCaptor<CosmosContainerProperties> containerPropertiesCaptor = // 创建容器属性参数捕获器
        ArgumentCaptor.forClass(CosmosContainerProperties.class); // 捕获CosmosContainerProperties类型的参数

    verify(database).createContainerIfNotExists(containerPropertiesCaptor.capture()); // 验证数据库调用了createContainerIfNotExists方法,并捕获容器属性参数
    assertThat(containerPropertiesCaptor.getValue().getId()).isEqualTo(table); // 断言捕获的容器属性的ID等于表名

    // check index related info // 检查索引相关信息
    IndexingPolicy indexingPolicy = containerPropertiesCaptor.getValue().getIndexingPolicy(); // 获取捕获的容器属性的索引策略
    assertThat(indexingPolicy.getIncludedPaths().size()).isEqualTo(2); // 断言索引策略的包含路径数量为2
    assertThat(indexingPolicy.getIncludedPaths().get(0).getPath()) // 断言第一个包含路径
        .isEqualTo("/concatenatedPartitionKey/?"); // 等于连接分区键路径
    assertThat(indexingPolicy.getIncludedPaths().get(1).getPath()) // 断言第二个包含路径
        .isEqualTo("/values/c3/?"); // 等于c3列的值路径
    assertThat(indexingPolicy.getExcludedPaths().size()).isEqualTo(1); // 断言索引策略的排除路径数量为1
    assertThat(indexingPolicy.getExcludedPaths().get(0).getPath()).isEqualTo("/*"); // 断言第一个排除路径为所有路径
    assertThat(indexingPolicy.getCompositeIndexes().size()).isEqualTo(0); // 断言复合索引数量为0

    verify(client).createDatabaseIfNotExists(eq(METADATA_DATABASE), any()); // 验证客户端调用了createDatabaseIfNotExists方法

    verify(metadataDatabase).createContainerIfNotExists(any()); // 验证元数据数据库调用了createContainerIfNotExists方法
    verify(metadataContainer).upsertItem(cosmosTableMetadata); // 验证元数据容器调用了upsertItem方法更新或插入表元数据
    verify(storedProcedure).read(); // 验证存储过程调用了read方法读取存储过程
    verify(scripts).createStoredProcedure(any()); // 验证脚本管理调用了createStoredProcedure方法创建存储过程
  }

  @Test // 标记这是一个测试方法
  public void repairTable_WhenTableAlreadyExistsWithoutIndex_ShouldCreateIndex() // 测试修复表时,如果表已存在但没有索引,应该创建索引
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "tbl"; // 定义测试用的表名称
    TableMetadata tableMetadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata
            .addColumn("c1", DataType.INT) // 添加列c1,数据类型为INT
            .addColumn("c2", DataType.TEXT) // 添加列c2,数据类型为TEXT
            .addColumn("c3", DataType.BIGINT) // 添加列c3,数据类型为BIGINT
            .addPartitionKey("c1") // 添加分区键c1
            .addSecondaryIndex("c3") // 添加二级索引c3
            .build(); // 构建TableMetadata对象
    when(client.getDatabase(namespace)).thenReturn(database); // 配置客户端返回指定命名空间的数据库
    when(database.getContainer(table)).thenReturn(container); // 配置数据库返回指定名称的容器
    // Metadata container // 元数据容器
    CosmosContainer metadataContainer = mock(CosmosContainer.class); // 模拟元数据容器对象
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    when(client.getDatabase(METADATA_DATABASE)).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(metadataContainer); // 返回表元数据容器
    // Stored procedure exists // 存储过程已存在
    CosmosScripts scripts = mock(CosmosScripts.class); // 模拟脚本管理对象
    when(container.getScripts()).thenReturn(scripts); // 配置容器返回脚本管理对象
    CosmosStoredProcedure storedProcedure = mock(CosmosStoredProcedure.class); // 模拟存储过程对象
    when(scripts.getStoredProcedure(CosmosAdmin.STORED_PROCEDURE_FILE_NAME)) // 配置脚本管理获取存储过程
        .thenReturn(storedProcedure); // 返回存储过程对象
    // Existing container properties // 现有容器属性
    CosmosContainerResponse response = mock(CosmosContainerResponse.class); // 模拟容器响应对象
    when(database.createContainerIfNotExists(table, "/concatenatedPartitionKey")) // 配置数据库创建容器(如果不存在)
        .thenReturn(response); // 返回容器响应
    CosmosContainerProperties properties = mock(CosmosContainerProperties.class); // 模拟容器属性对象
    when(response.getProperties()).thenReturn(properties); // 配置容器响应返回容器属性

    // Act // 测试执行阶段
    admin.repairTable(namespace, table, tableMetadata, Collections.emptyMap()); // 调用被测试的repairTable方法

    // Assert // 测试断言阶段
    verify(container, times(1)).replace(properties); // 验证容器调用了1次replace方法替换容器属性
    verify(properties, times(1)).setIndexingPolicy(any(IndexingPolicy.class)); // 验证容器属性调用了1次setIndexingPolicy方法设置索引策略
  }

  @Test // 标记这是一个测试方法
  public void addNewColumnToTable_ShouldWorkProperly() throws ExecutionException { // 测试向表添加新列功能应该正常工作
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "table"; // 定义测试用的表名称
    String currentColumn = "c1"; // 定义现有列名
    String newColumn = "c2"; // 定义新列名
    String fullTableName = getFullTableName(namespace, table); // 获取完整表名
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosItemResponse<CosmosTableMetadata> response = mock(CosmosItemResponse.class); // 模拟项响应对象

    when(client.getDatabase(METADATA_DATABASE)).thenReturn(database); // 配置客户端返回元数据数据库
    when(database.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)).thenReturn(container); // 配置数据库返回表元数据容器
    when(container.readItem( // 配置容器读取项的行为
            anyString(), // 任意字符串参数(完整表名)
            any(PartitionKey.class), // 任意分区键参数
            ArgumentMatchers.<Class<CosmosTableMetadata>>any())) // 任意类类型参数(CosmosTableMetadata类)
        .thenReturn(response); // 返回项响应

    CosmosTableMetadata cosmosTableMetadata = // 构建Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .partitionKeyNames(Sets.newLinkedHashSet(currentColumn)) // 设置分区键为c1
            .columns(ImmutableMap.of(currentColumn, "text")) // 设置列的元数据映射(只有c1列)
            .build(); // 构建CosmosTableMetadata对象

    when(response.getItem()).thenReturn(cosmosTableMetadata); // 配置项响应返回Cosmos表元数据

    // Act // 测试执行阶段
    admin.addNewColumnToTable(namespace, table, newColumn, DataType.INT); // 调用被测试的addNewColumnToTable方法添加新列c2,类型为INT

    // Assert // 测试断言阶段
    verify(container) // 验证容器调用了readItem方法
        .readItem(fullTableName, new PartitionKey(fullTableName), CosmosTableMetadata.class); // 使用完整表名和分区键读取表元数据

    CosmosTableMetadata expectedCosmosTableMetadata = // 构建预期的Cosmos表元数据对象
        CosmosTableMetadata.newBuilder() // 使用构建器模式创建CosmosTableMetadata
            .id(fullTableName) // 设置ID为完整表名
            .partitionKeyNames(Sets.newLinkedHashSet(currentColumn)) // 设置分区键为c1
            .columns(ImmutableMap.of(currentColumn, "text", newColumn, "int")) // 设置列的元数据映射(包含c1和新添加的c2)
            .build(); // 构建CosmosTableMetadata对象
    verify(container).upsertItem(expectedCosmosTableMetadata); // 验证容器调用了upsertItem方法更新或插入表元数据
  }

  @Test // 标记这是一个测试方法
  public void unsupportedOperations_ShouldThrowUnsupportedException() { // 测试不支持的操作应该抛出不支持操作异常
    // Arrange // 测试准备阶段
    String namespace = "sample_ns"; // 定义测试用的命名空间名称
    String table = "tbl"; // 定义测试用的表名称
    String column = "col"; // 定义测试用的列名

    // Act // 测试执行阶段
    Throwable thrown1 = // 捕获第一个异常
        catchThrowable( // 捕获异常
            () -> // Lambda表达式
                admin.importTable( // 调用importTable方法
                    namespace, table, Collections.emptyMap(), Collections.emptyMap())); // 传入命名空间、表名和空的配置Map
    Throwable thrown2 = catchThrowable(() -> admin.dropColumnFromTable(namespace, table, column)); // 捕获第二个异常:调用dropColumnFromTable方法
    Throwable thrown3 = // 捕获第三个异常
        catchThrowable(() -> admin.renameColumn(namespace, table, column, "newCol")); // 调用renameColumn方法
    Throwable thrown4 = // 捕获第四个异常
        catchThrowable(() -> admin.renameTable(namespace, table, "newTable")); // 调用renameTable方法
    Throwable thrown5 = // 捕获第五个异常
        catchThrowable(() -> admin.alterColumnType(namespace, table, column, DataType.INT)); // 调用alterColumnType方法

    // Assert // 测试断言阶段
    assertThat(thrown1).isInstanceOf(UnsupportedOperationException.class); // 验证第一个异常类型为UnsupportedOperationException
    assertThat(thrown2).isInstanceOf(UnsupportedOperationException.class); // 验证第二个异常类型为UnsupportedOperationException
    assertThat(thrown3).isInstanceOf(UnsupportedOperationException.class); // 验证第三个异常类型为UnsupportedOperationException
    assertThat(thrown4).isInstanceOf(UnsupportedOperationException.class); // 验证第四个异常类型为UnsupportedOperationException
    assertThat(thrown5).isInstanceOf(UnsupportedOperationException.class); // 验证第五个异常类型为UnsupportedOperationException
  }

  @Test // 标记这是一个测试方法
  public void getNamespaceNames_NonExistingNamespacesContainer_ShouldReturnEmptySet() // 测试获取命名空间名称时,如果命名空间容器不存在,应该返回空集合
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    when(client.getDatabase(anyString())).thenThrow(notFoundException); // 配置客户端获取数据库时抛出未找到异常

    // Act // 测试执行阶段
    Set<String> actualNamespaces = admin.getNamespaceNames(); // 调用被测试的getNamespaceNames方法获取命名空间名称集合

    // Assert // 测试断言阶段
    assertThat(actualNamespaces).isEmpty(); // 断言实际命名空间名称集合为空
    verify(client).getDatabase(METADATA_DATABASE); // 验证客户端调用了getDatabase方法获取元数据数据库
  }

  @Test // 标记这是一个测试方法
  public void getNamespaceNames_ShouldWorkProperly() throws ExecutionException { // 测试获取命名空间名称功能应该正常工作
    // Arrange // 测试准备阶段
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(anyString())).thenReturn(namespacesContainer); // 配置元数据数据库返回命名空间容器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosNamespace> pagedIterable = mock(CosmosPagedIterable.class); // 模拟Cosmos命名空间分页可迭代集合对象
    when(namespacesContainer.queryItems(anyString(), any(), eq(CosmosNamespace.class))) // 配置命名空间容器查询项的行为
        .thenReturn(pagedIterable); // 返回分页可迭代集合
    when(pagedIterable.stream()) // 配置分页可迭代集合的流
        .thenReturn(Stream.of(new CosmosNamespace("ns1"), new CosmosNamespace("ns2"))); // 返回包含ns1和ns2命名空间的流

    // Act // 测试执行阶段
    Set<String> actualNamespaces = admin.getNamespaceNames(); // 调用被测试的getNamespaceNames方法获取命名空间名称集合

    // Assert // 测试断言阶段
    verify(client, times(2)).getDatabase(METADATA_DATABASE); // 验证客户端调用了2次getDatabase方法获取元数据数据库
    verify(metadataDatabase, times(2)).getContainer(CosmosAdmin.NAMESPACES_CONTAINER); // 验证元数据数据库调用了2次getContainer方法获取命名空间容器
    verify(namespacesContainer) // 验证命名空间容器调用了queryItems方法
        .queryItems( // 查询项
            eq("SELECT * FROM container"), // 使用SQL查询语句选择所有项
            any(CosmosQueryRequestOptions.class), // 使用任意查询请求选项
            eq(CosmosNamespace.class)); // 查询结果类型为CosmosNamespace类
    assertThat(actualNamespaces).containsOnly("ns1", "ns2"); // 断言实际命名空间名称集合只包含"ns1"和"ns2"
  }

  @Test // 标记这是一个测试方法
  public void namespaceExists_WithExistingNamespace_ShouldReturnTrue() throws ExecutionException { // 测试检查命名空间是否存在时,如果命名空间存在,应该返回true
    // Arrange // 测试准备阶段
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(anyString())).thenReturn(namespacesContainer); // 配置元数据数据库返回命名空间容器

    // Act Assert // 测试执行和断言阶段
    assertThat(admin.namespaceExists("ns")).isTrue(); // 断言调用namespaceExists方法返回true

    verify(client).getDatabase(METADATA_DATABASE); // 验证客户端调用了getDatabase方法获取元数据数据库
    verify(metadataDatabase).getContainer(CosmosAdmin.NAMESPACES_CONTAINER); // 验证元数据数据库调用了getContainer方法获取命名空间容器
    verify(namespacesContainer).readItem("ns", new PartitionKey("ns"), CosmosNamespace.class); // 验证命名空间容器调用了readItem方法读取命名空间项
  }

  @Test // 标记这是一个测试方法
  public void namespaceExists_WithNonExistingMetadataDatabase_ShouldReturnFalse() // 测试检查命名空间是否存在时,如果元数据数据库不存在,应该返回false
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    when(client.getDatabase(anyString())).thenThrow(notFoundException); // 配置客户端获取数据库时抛出未找到异常

    // Act Assert // 测试执行和断言阶段
    assertThat(admin.namespaceExists("ns")).isFalse(); // 断言调用namespaceExists方法返回false

    verify(client).getDatabase(METADATA_DATABASE); // 验证客户端调用了getDatabase方法获取元数据数据库
  }

  @Test // 标记这是一个测试方法
  public void // 测试方法名开始
      repairNamespace_WithCustomRuBelow4000_ShouldCreateDatabaseIfNotExistsWithManualThroughput() // 测试修复命名空间时,如果自定义RU小于4000,应该创建数据库(如果不存在)并使用手动吞吐量
          throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String throughput = "2000"; // 定义自定义吞吐量RU值为2000
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenThrow(notFoundException) // 第一次调用时抛出未找到异常
        .thenReturn(namespacesContainer); // 第二次调用时返回命名空间容器

    // Act // 测试执行阶段
    admin.repairNamespace( // 调用被测试的repairNamespace方法
        namespace, Collections.singletonMap(CosmosAdmin.REQUEST_UNIT, throughput)); // 传入命名空间和包含吞吐量配置的Map

    // Assert // 测试断言阶段
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(namespace), // 使用命名空间作为数据库名
            refEq(ThroughputProperties.createManualThroughput(Integer.parseInt(throughput)))); // 使用手动吞吐量属性,值为2000
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt(CosmosAdmin.DEFAULT_REQUEST_UNIT)))); // 使用默认的RU值400
    verify(client, times(4)).getDatabase(METADATA_DATABASE); // 验证客户端调用了4次getDatabase方法获取元数据数据库
    verify(metadataDatabase).createContainerIfNotExists(CosmosAdmin.NAMESPACES_CONTAINER, "/id"); // 验证元数据数据库调用了createContainerIfNotExists方法创建命名空间容器
    verify(namespacesContainer).createItem(new CosmosNamespace(METADATA_DATABASE)); // 验证命名空间容器调用了createItem方法创建元数据数据库命名空间项
    verify(namespacesContainer).upsertItem(new CosmosNamespace(namespace)); // 验证命名空间容器调用了upsertItem方法更新或插入用户命名空间项
  }

  @Test // 标记这是一个测试方法
  public void // 测试方法名开始
      repairNamespace_WithCustomRuEqualTo4000_ShouldCreateDatabaseIfNotExistsWithAutoscaledThroughput() // 测试修复命名空间时,如果自定义RU等于4000,应该创建数据库(如果不存在)并使用自动扩展吞吐量
          throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String throughput = "4000"; // 定义自定义吞吐量RU值为4000
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenThrow(notFoundException) // 第一次调用时抛出未找到异常
        .thenReturn(namespacesContainer); // 第二次调用时返回命名空间容器

    // Act // 测试执行阶段
    admin.repairNamespace( // 调用被测试的repairNamespace方法
        namespace, Collections.singletonMap(CosmosAdmin.REQUEST_UNIT, throughput)); // 传入命名空间和包含吞吐量配置的Map

    // Assert // 测试断言阶段
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(namespace), // 使用命名空间作为数据库名
            refEq(ThroughputProperties.createAutoscaledThroughput(Integer.parseInt(throughput)))); // 使用自动扩展吞吐量属性,值为4000
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt(CosmosAdmin.DEFAULT_REQUEST_UNIT)))); // 使用默认的RU值400
    verify(client, times(4)).getDatabase(METADATA_DATABASE); // 验证客户端调用了4次getDatabase方法获取元数据数据库
    verify(metadataDatabase).createContainerIfNotExists(CosmosAdmin.NAMESPACES_CONTAINER, "/id"); // 验证元数据数据库调用了createContainerIfNotExists方法创建命名空间容器
    verify(namespacesContainer).createItem(new CosmosNamespace(METADATA_DATABASE)); // 验证命名空间容器调用了createItem方法创建元数据数据库命名空间项
    verify(namespacesContainer).upsertItem(new CosmosNamespace(namespace)); // 验证命名空间容器调用了upsertItem方法更新或插入用户命名空间项
  }

  @Test // 标记这是一个测试方法
  public void // 测试方法名开始
      repairNamespace_WithCustomRuEqualTo4000AndNoScaling_ShouldCreateDatabaseIfNotExistsWithManualThroughput() // 测试修复命名空间时,如果自定义RU等于4000且禁用自动扩展,应该创建数据库(如果不存在)并使用手动吞吐量
          throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 测试准备阶段
    String namespace = "ns"; // 定义测试用的命名空间名称
    String throughput = "4000"; // 定义自定义吞吐量RU值为4000
    String noScaling = "true"; // 定义禁用自动扩展标志为true
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenThrow(notFoundException) // 第一次调用时抛出未找到异常
        .thenReturn(namespacesContainer); // 第二次调用时返回命名空间容器

    // Act // 测试执行阶段
    admin.repairNamespace( // 调用被测试的repairNamespace方法
        namespace, // 传入命名空间
        ImmutableMap.of(CosmosAdmin.REQUEST_UNIT, throughput, CosmosAdmin.NO_SCALING, noScaling)); // 传入包含吞吐量和禁用自动扩展配置的不可变Map

    // Assert // 测试断言阶段
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(namespace), // 使用命名空间作为数据库名
            refEq(ThroughputProperties.createManualThroughput(Integer.parseInt(throughput)))); // 使用手动吞吐量属性,值为4000
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt(CosmosAdmin.DEFAULT_REQUEST_UNIT)))); // 使用默认的RU值400
    verify(client, times(4)).getDatabase(METADATA_DATABASE); // 验证客户端调用了4次getDatabase方法获取元数据数据库
    verify(metadataDatabase).createContainerIfNotExists(CosmosAdmin.NAMESPACES_CONTAINER, "/id"); // 验证元数据数据库调用了createContainerIfNotExists方法创建命名空间容器
    verify(namespacesContainer).createItem(new CosmosNamespace(METADATA_DATABASE)); // 验证命名空间容器调用了createItem方法创建元数据数据库命名空间项
    verify(namespacesContainer).upsertItem(new CosmosNamespace(namespace)); // 验证命名空间容器调用了upsertItem方法更新或插入用户命名空间项
  }

  @Test // 标记这是一个测试方法
  public void upgrade_WithExistingTables_ShouldUpsertNamespaces() throws ExecutionException { // 测试升级功能时,如果存在表,应该更新或插入命名空间
    // Arrange // 测试准备阶段
    CosmosDatabase metadataDatabase = mock(CosmosDatabase.class); // 模拟元数据数据库对象
    CosmosContainer namespacesContainer = mock(CosmosContainer.class); // 模拟命名空间容器对象
    CosmosContainer tableMetadataContainer = mock(CosmosContainer.class); // 模拟表元数据容器对象
    when(client.getDatabase(anyString())).thenReturn(metadataDatabase); // 配置客户端返回元数据数据库
    when(metadataDatabase.getContainer(CosmosAdmin.NAMESPACES_CONTAINER)) // 配置元数据数据库获取命名空间容器
        .thenThrow(notFoundException) // 第一次调用时抛出未找到异常
        .thenReturn(namespacesContainer); // 第二次调用时返回命名空间容器
    when(metadataDatabase.getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER)) // 配置元数据数据库获取表元数据容器
        .thenReturn(tableMetadataContainer); // 返回表元数据容器
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    CosmosPagedIterable<CosmosTableMetadata> cosmosPagedIterable = mock(CosmosPagedIterable.class); // 模拟表元数据分页可迭代集合对象
    CosmosTableMetadata tableMetadata1 = CosmosTableMetadata.newBuilder().id("ns1.tbl1").build(); // 构建表元数据1,ID为"ns1.tbl1"
    CosmosTableMetadata tableMetadata2 = CosmosTableMetadata.newBuilder().id("ns1.tbl2").build(); // 构建表元数据2,ID为"ns1.tbl2"
    CosmosTableMetadata tableMetadata3 = CosmosTableMetadata.newBuilder().id("ns2.tbl3").build(); // 构建表元数据3,ID为"ns2.tbl3"
    when(cosmosPagedIterable.stream()) // 配置分页可迭代集合的流
        .thenReturn(Stream.of(tableMetadata1, tableMetadata2, tableMetadata3)); // 返回包含三个表元数据的流
    when(tableMetadataContainer.queryItems(anyString(), any(), eq(CosmosTableMetadata.class))) // 配置表元数据容器查询项的行为
        .thenReturn(cosmosPagedIterable); // 返回表元数据分页可迭代集合

    // Act // 测试执行阶段
    admin.upgrade(Collections.emptyMap()); // 调用被测试的upgrade方法

    // Assert // 测试断言阶段
    verify(client, times(7)).getDatabase(METADATA_DATABASE); // 验证客户端调用了7次getDatabase方法获取元数据数据库
    verify(metadataDatabase, times(2)).getContainer(CosmosAdmin.TABLE_METADATA_CONTAINER); // 验证元数据数据库调用了2次getContainer方法获取表元数据容器
    verify(tableMetadataContainer).read(); // 验证表元数据容器调用了read方法读取容器
    verify(client) // 验证客户端调用了createDatabaseIfNotExists方法
        .createDatabaseIfNotExists( // 如果不存在则创建数据库
            eq(METADATA_DATABASE), // 元数据数据库名称
            refEq( // 引用相等比较
                ThroughputProperties.createManualThroughput( // 创建手动吞吐量属性
                    Integer.parseInt(CosmosAdmin.DEFAULT_REQUEST_UNIT)))); // 使用默认的RU值400
    verify(metadataDatabase).createContainerIfNotExists(CosmosAdmin.NAMESPACES_CONTAINER, "/id"); // 验证元数据数据库调用了createContainerIfNotExists方法创建命名空间容器
    verify(namespacesContainer).createItem(new CosmosNamespace(METADATA_DATABASE)); // 验证命名空间容器调用了createItem方法创建元数据数据库命名空间项
    verify(tableMetadataContainer) // 验证表元数据容器调用了queryItems方法
        .queryItems( // 查询项
            eq("SELECT container.id FROM container"), // 使用SQL查询语句选择容器ID
            any(CosmosQueryRequestOptions.class), // 使用任意查询请求选项
            eq(CosmosTableMetadata.class)); // 查询结果类型为CosmosTableMetadata类
    verify(metadataDatabase, times(4)).getContainer(CosmosAdmin.NAMESPACES_CONTAINER); // 验证元数据数据库调用了4次getContainer方法获取命名空间容器
    verify(namespacesContainer).upsertItem(new CosmosNamespace("ns1")); // 验证命名空间容器调用了upsertItem方法更新或插入ns1命名空间
    verify(namespacesContainer).upsertItem(new CosmosNamespace("ns2")); // 验证命名空间容器调用了upsertItem方法更新或插入ns2命名空间
  }
} // 类结束括号