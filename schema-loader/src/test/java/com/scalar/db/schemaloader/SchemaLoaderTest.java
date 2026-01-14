package com.scalar.db.schemaloader;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;

public class SchemaLoaderTest { // SchemaLoader单元测试类,用于测试SchemaLoader的各种加载、卸载、修复和导入功能

  private AutoCloseable closeable; // Mockito注解自动关闭资源,用于测试后清理Mock对象
  private MockedStatic<SchemaLoader> schemaLoaderMockedStatic; // Mock的SchemaLoader静态方法,用于拦截和验证静态方法调用

  @Mock private SchemaOperator operator; // Mock的SchemaOperator对象,用于执行实际的数据库表操作
  @Mock private SchemaParser parser; // Mock的SchemaParser对象,用于解析schema文件
  @Mock private ImportSchemaParser importSchemaParser; // Mock的ImportSchemaParser对象,用于解析导入的schema

  @Mock private Path configFilePath; // Mock的配置文件路径对象
  @Mock private Properties configProperties; // Mock的配置属性对象
  @Mock private Path schemaFilePath; // Mock的schema文件路径对象
  private static final String SERIALIZED_SCHEMA_JSON = "some_schema"; // 序列化的schema JSON字符串常量,用于测试
  @Mock private Map<String, String> options; // Mock的选项Map对象,用于传递额外配置

  @BeforeEach
  public void setUp() throws SchemaLoaderException { // 每个测试方法执行前的初始化设置
    closeable = MockitoAnnotations.openMocks(this); // 初始化Mock注解

    // Arrange
    schemaLoaderMockedStatic = mockStatic(SchemaLoader.class, CALLS_REAL_METHODS); // 创建SchemaLoader的静态Mock,允许调用真实方法
    schemaLoaderMockedStatic.when(() -> SchemaLoader.getSchemaOperator(any())).thenReturn(operator); // 设置getSchemaOperator方法返回Mock的operator
    schemaLoaderMockedStatic
        .when(() -> SchemaLoader.getSchemaParser(any(), anyMap()))
        .thenReturn(parser); // 设置getSchemaParser方法返回Mock的parser
    schemaLoaderMockedStatic
        .when(() -> SchemaLoader.getImportSchemaParser(any(), anyMap()))
        .thenReturn(importSchemaParser); // 设置getImportSchemaParser方法返回Mock的importSchemaParser
    when(parser.parse()).thenReturn(Collections.emptyList()); // 设置parser的parse方法返回空列表
    when(importSchemaParser.parse()).thenReturn(Collections.emptyList()); // 设置importSchemaParser的parse方法返回空列表
  }

  @AfterEach
  public void tearDown() throws Exception { // 每个测试方法执行后的清理工作
    schemaLoaderMockedStatic.close(); // 关闭SchemaLoader的静态Mock
    closeable.close(); // 关闭Mockito注解的自动关闭资源
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigFileAndSchemaFileWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和schema文件加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, schemaFilePath, options, true, withReplicationTables); // 调用SchemaLoader.load方法,传入配置文件路径、schema文件路径、选项、创建协调器表标志和是否创建复制表标志

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigFileAndSchemaFileWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和schema文件加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, schemaFilePath, options, false, withReplicationTables); // 调用SchemaLoader.load方法,不创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigFileAndNullSchemaFileWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和null schema文件加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, (Path) null, options, true, withReplicationTables); // 调用SchemaLoader.load方法,schema文件路径为null

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用(因为schema文件为null)
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigFileAndNullSchemaFileWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和null schema文件加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, (Path) null, options, false, withReplicationTables); // 调用SchemaLoader.load方法,schema文件路径为null,不创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigFileAndSerializedSchemaJsonWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和序列化schema JSON加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, SERIALIZED_SCHEMA_JSON, options, true, withReplicationTables); // 调用SchemaLoader.load方法,使用序列化的schema JSON字符串

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigFileAndSerializedSchemaJsonWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和序列化schema JSON加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(
        configFilePath, SERIALIZED_SCHEMA_JSON, options, false, withReplicationTables); // 调用SchemaLoader.load方法,使用序列化的schema JSON字符串,不创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigFileAndNullSerializedSchemaJsonWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和null序列化schema JSON加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, (String) null, options, true, withReplicationTables); // 调用SchemaLoader.load方法,序列化schema JSON为null

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用(因为schema为null)
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigFileAndNullSerializedSchemaJsonWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和null序列化schema JSON加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, (String) null, options, false, withReplicationTables); // 调用SchemaLoader.load方法,序列化schema JSON为null,不创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigPropertiesAndSchemaFileWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和schema文件加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, schemaFilePath, options, true, withReplicationTables); // 调用SchemaLoader.load方法,使用配置属性对象

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigPropertiesAndSchemaFileWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和schema文件加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, schemaFilePath, options, false, withReplicationTables); // 调用SchemaLoader.load方法,使用配置属性对象,不创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigPropertiesAndNullSchemaFileWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和null schema文件加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, (Path) null, options, true, withReplicationTables); // 调用SchemaLoader.load方法,使用配置属性对象,schema文件路径为null

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigPropertiesAndNullSchemaFileWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和null schema文件加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, (Path) null, options, false, withReplicationTables); // 调用SchemaLoader.load方法,使用配置属性对象,schema文件路径为null,不创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigPropertiesAndSerializedSchemaJsonWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和序列化schema JSON加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(
        configProperties, SERIALIZED_SCHEMA_JSON, options, true, withReplicationTables); // 调用SchemaLoader.load方法,使用配置属性对象和序列化schema JSON

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigPropertiesAndSerializedSchemaJsonWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和序列化schema JSON加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(
        configProperties, SERIALIZED_SCHEMA_JSON, options, false, withReplicationTables); // 调用SchemaLoader.load方法,使用配置属性对象和序列化schema JSON,不创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigPropertiesAndNullSerializedSchemaJsonWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和null序列化schema JSON加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, (String) null, options, true, withReplicationTables); // 调用SchemaLoader.load方法,使用配置属性对象,序列化schema JSON为null

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      load_WithConfigPropertiesAndNullSerializedSchemaJsonWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和null序列化schema JSON加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, (String) null, options, false, withReplicationTables); // 调用SchemaLoader.load方法,使用配置属性对象,序列化schema JSON为null,不创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要创建复制表
      verify(operator).createReplicationTables(options); // 验证operator的createReplicationTables方法被调用
    } else { // 如果不需要创建复制表
      verify(operator, never()).createReplicationTables(options); // 验证operator的createReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigFileAndSchemaFileWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和schema文件卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, schemaFilePath, true, withReplicationTables); // 调用SchemaLoader.unload方法,删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigFileAndSchemaFileWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和schema文件卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, schemaFilePath, false, withReplicationTables); // 调用SchemaLoader.unload方法,不删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigFileAndNullSchemaFileWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和null schema文件卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, (Path) null, true, withReplicationTables); // 调用SchemaLoader.unload方法,schema文件路径为null,删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigFileAndNullSchemaFileWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和null schema文件卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, (Path) null, false, withReplicationTables); // 调用SchemaLoader.unload方法,schema文件路径为null,不删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigFileAndSerializedSchemaJsonWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和序列化schema JSON卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, SERIALIZED_SCHEMA_JSON, true, withReplicationTables); // 调用SchemaLoader.unload方法,使用序列化的schema JSON,删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigFileAndSerializedSchemaJsonWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和序列化schema JSON卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, SERIALIZED_SCHEMA_JSON, false, withReplicationTables); // 调用SchemaLoader.unload方法,使用序列化的schema JSON,不删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigFileAndNullSerializedSchemaJsonWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和null序列化schema JSON卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, (String) null, true, withReplicationTables); // 调用SchemaLoader.unload方法,序列化schema JSON为null,删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigFileAndNullSerializedSchemaJsonWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件和null序列化schema JSON卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, (String) null, false, withReplicationTables); // 调用SchemaLoader.unload方法,序列化schema JSON为null,不删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigPropertiesAndSchemaFileWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和schema文件卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, schemaFilePath, true, withReplicationTables); // 调用SchemaLoader.unload方法,使用配置属性对象,删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigPropertiesAndSchemaFileWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和schema文件卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, schemaFilePath, false, withReplicationTables); // 调用SchemaLoader.unload方法,使用配置属性对象,不删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigPropertiesAndNullSchemaFileWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和null schema文件卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, (Path) null, true, withReplicationTables); // 调用SchemaLoader.unload方法,使用配置属性对象,schema文件路径为null,删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigPropertiesAndNullSchemaFileWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和null schema文件卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, (Path) null, false, withReplicationTables); // 调用SchemaLoader.unload方法,使用配置属性对象,schema文件路径为null,不删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigPropertiesAndSerializedSchemaJsonWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和序列化schema JSON卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, SERIALIZED_SCHEMA_JSON, true, withReplicationTables); // 调用SchemaLoader.unload方法,使用配置属性对象和序列化schema JSON,删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigPropertiesAndSerializedSchemaJsonWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和序列化schema JSON卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, SERIALIZED_SCHEMA_JSON, false, withReplicationTables); // 调用SchemaLoader.unload方法,使用配置属性对象和序列化schema JSON,不删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigPropertiesAndNullSerializedSchemaJsonWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和null序列化schema JSON卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, (String) null, true, withReplicationTables); // 调用SchemaLoader.unload方法,使用配置属性对象,序列化schema JSON为null,删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      unload_WithConfigPropertiesAndNullSerializedSchemaJsonWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和null序列化schema JSON卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, (String) null, false, withReplicationTables); // 调用SchemaLoader.unload方法,使用配置属性对象,序列化schema JSON为null,不删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要删除复制表
      verify(operator).dropReplicationTables(); // 验证operator的dropReplicationTables方法被调用
    } else { // 如果不需要删除复制表
      verify(operator, never()).dropReplicationTables(); // 验证operator的dropReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      repairAll_WithConfigFilePathAndSerializedSchemaAndDoRepairCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件路径和序列化schema修复所有,修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(
        configFilePath, SERIALIZED_SCHEMA_JSON, options, true, withReplicationTables); // 调用SchemaLoader.repairAll方法,修复所有表包括协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator).repairCoordinatorTables(options); // 验证operator的repairCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要修复复制表
      verify(operator).repairReplicationTables(options); // 验证operator的repairReplicationTables方法被调用
    } else { // 如果不需要修复复制表
      verify(operator, never()).repairReplicationTables(options); // 验证operator的repairReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      repairAll_WithConfigFilePathAndSerializedSchemaAndDoNotRepairCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件路径和序列化schema修复所有,不修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(
        configFilePath, SERIALIZED_SCHEMA_JSON, options, false, withReplicationTables); // 调用SchemaLoader.repairAll方法,不修复协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator, never()).repairCoordinatorTables(anyMap()); // 验证operator的repairCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要修复复制表
      verify(operator).repairReplicationTables(options); // 验证operator的repairReplicationTables方法被调用
    } else { // 如果不需要修复复制表
      verify(operator, never()).repairReplicationTables(options); // 验证operator的repairReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      repairAll_WithConfigPropertiesAndSerializedSchemaAndDoRepairCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和序列化schema修复所有,修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(
        configProperties, SERIALIZED_SCHEMA_JSON, options, true, withReplicationTables); // 调用SchemaLoader.repairAll方法,使用配置属性对象,修复所有表包括协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator).repairCoordinatorTables(options); // 验证operator的repairCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要修复复制表
      verify(operator).repairReplicationTables(options); // 验证operator的repairReplicationTables方法被调用
    } else { // 如果不需要修复复制表
      verify(operator, never()).repairReplicationTables(options); // 验证operator的repairReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      repairAll_WithConfigPropertiesAndSerializedSchemaAndDoNotRepairCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和序列化schema修复所有,不修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(
        configProperties, SERIALIZED_SCHEMA_JSON, options, false, withReplicationTables); // 调用SchemaLoader.repairAll方法,使用配置属性对象,不修复协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator, never()).repairCoordinatorTables(anyMap()); // 验证operator的repairCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要修复复制表
      verify(operator).repairReplicationTables(options); // 验证operator的repairReplicationTables方法被调用
    } else { // 如果不需要修复复制表
      verify(operator, never()).repairReplicationTables(options); // 验证operator的repairReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      repairAll_WithConfigPropertiesAndSchemaFilePathAndDoRepairCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和schema文件路径修复所有,修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configProperties, schemaFilePath, options, true, withReplicationTables); // 调用SchemaLoader.repairAll方法,使用配置属性对象和schema文件路径,修复所有表包括协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator).repairCoordinatorTables(options); // 验证operator的repairCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要修复复制表
      verify(operator).repairReplicationTables(options); // 验证operator的repairReplicationTables方法被调用
    } else { // 如果不需要修复复制表
      verify(operator, never()).repairReplicationTables(options); // 验证operator的repairReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      repairAll_WithConfigPropertiesAndSchemaFilePathAndDoNotRepairCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置属性和schema文件路径修复所有,不修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configProperties, schemaFilePath, options, false, withReplicationTables); // 调用SchemaLoader.repairAll方法,使用配置属性对象和schema文件路径,不修复协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator, never()).repairCoordinatorTables(anyMap()); // 验证operator的repairCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要修复复制表
      verify(operator).repairReplicationTables(options); // 验证operator的repairReplicationTables方法被调用
    } else { // 如果不需要修复复制表
      verify(operator, never()).repairReplicationTables(options); // 验证operator的repairReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      repairAll_WithConfigFilePathAndSchemaFilePathAndDoRepairCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件路径和schema文件路径修复所有,修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configFilePath, schemaFilePath, options, true, withReplicationTables); // 调用SchemaLoader.repairAll方法,使用配置文件路径和schema文件路径,修复所有表包括协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator).repairCoordinatorTables(options); // 验证operator的repairCoordinatorTables方法被调用
    if (withReplicationTables) { // 如果需要修复复制表
      verify(operator).repairReplicationTables(options); // 验证operator的repairReplicationTables方法被调用
    } else { // 如果不需要修复复制表
      verify(operator, never()).repairReplicationTables(options); // 验证operator的repairReplicationTables方法未被调用
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  public void
      repairAll_WithConfigFilePathAndSchemaFilePathAndDoNotRepairCoordinatorTables_ShouldCallParserAndOperatorProperly(
          boolean withReplicationTables) throws Exception { // 参数化测试:使用配置文件路径和schema文件路径修复所有,不修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configFilePath, schemaFilePath, options, false, withReplicationTables); // 调用SchemaLoader.repairAll方法,使用配置文件路径和schema文件路径,不修复协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator, never()).repairCoordinatorTables(anyMap()); // 验证operator的repairCoordinatorTables方法未被调用
    if (withReplicationTables) { // 如果需要修复复制表
      verify(operator).repairReplicationTables(options); // 验证operator的repairReplicationTables方法被调用
    } else { // 如果不需要修复复制表
      verify(operator, never()).repairReplicationTables(options); // 验证operator的repairReplicationTables方法未被调用
    }
  }

  @Test
  public void
      load_WithConfigFileAndSchemaFileWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和schema文件加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, schemaFilePath, options, true); // 调用SchemaLoader.load方法,创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
  }

  @Test
  public void
      load_WithConfigFileAndSchemaFileWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和schema文件加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, schemaFilePath, options, false); // 调用SchemaLoader.load方法,不创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
  }

  @Test
  public void
      load_WithConfigFileAndNullSchemaFileWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和null schema文件加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, (Path) null, options, true); // 调用SchemaLoader.load方法,schema文件路径为null,创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
  }

  @Test
  public void
      load_WithConfigFileAndNullSchemaFileWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和null schema文件加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, (Path) null, options, false); // 调用SchemaLoader.load方法,schema文件路径为null,不创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
  }

  @Test
  public void
      load_WithConfigFileAndSerializedSchemaJsonWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和序列化schema JSON加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, SERIALIZED_SCHEMA_JSON, options, true); // 调用SchemaLoader.load方法,使用序列化的schema JSON,创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
  }

  @Test
  public void
      load_WithConfigFileAndSerializedSchemaJsonWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和序列化schema JSON加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, SERIALIZED_SCHEMA_JSON, options, false); // 调用SchemaLoader.load方法,使用序列化的schema JSON,不创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
  }

  @Test
  public void
      load_WithConfigFileAndNullSerializedSchemaJsonWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和null序列化schema JSON加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, (String) null, options, true); // 调用SchemaLoader.load方法,序列化schema JSON为null,创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
  }

  @Test
  public void
      load_WithConfigFileAndNullSerializedSchemaJsonWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和null序列化schema JSON加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configFilePath, (String) null, options, false); // 调用SchemaLoader.load方法,序列化schema JSON为null,不创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
  }

  @Test
  public void
      load_WithConfigPropertiesAndSchemaFileWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和schema文件加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, schemaFilePath, options, true); // 调用SchemaLoader.load方法,使用配置属性对象,创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
  }

  @Test
  public void
      load_WithConfigPropertiesAndSchemaFileWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和schema文件加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, schemaFilePath, options, false); // 调用SchemaLoader.load方法,使用配置属性对象,不创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
  }

  @Test
  public void
      load_WithConfigPropertiesAndNullSchemaFileWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和null schema文件加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, (Path) null, options, true); // 调用SchemaLoader.load方法,使用配置属性对象,schema文件路径为null,创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
  }

  @Test
  public void
      load_WithConfigPropertiesAndNullSchemaFileWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和null schema文件加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, (Path) null, options, false); // 调用SchemaLoader.load方法,使用配置属性对象,schema文件路径为null,不创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
  }

  @Test
  public void
      load_WithConfigPropertiesAndSerializedSchemaJsonWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和序列化schema JSON加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, SERIALIZED_SCHEMA_JSON, options, true); // 调用SchemaLoader.load方法,使用配置属性对象和序列化schema JSON,创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
  }

  @Test
  public void
      load_WithConfigPropertiesAndSerializedSchemaJsonWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和序列化schema JSON加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, SERIALIZED_SCHEMA_JSON, options, false); // 调用SchemaLoader.load方法,使用配置属性对象和序列化schema JSON,不创建协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
  }

  @Test
  public void
      load_WithConfigPropertiesAndNullSerializedSchemaJsonWithCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和null序列化schema JSON加载,创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, (String) null, options, true); // 调用SchemaLoader.load方法,使用配置属性对象,序列化schema JSON为null,创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法被调用
  }

  @Test
  public void
      load_WithConfigPropertiesAndNullSerializedSchemaJsonWithoutCreateCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和null序列化schema JSON加载,不创建协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.load(configProperties, (String) null, options, false); // 调用SchemaLoader.load方法,使用配置属性对象,序列化schema JSON为null,不创建协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).createTables(anyList()); // 验证operator的createTables方法被调用
    verify(operator, never()).createCoordinatorTables(options); // 验证operator的createCoordinatorTables方法未被调用
  }

  @Test
  public void
      unload_WithConfigFileAndSchemaFileWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和schema文件卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, schemaFilePath, true); // 调用SchemaLoader.unload方法,删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
  }

  @Test
  public void
      unload_WithConfigFileAndSchemaFileWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和schema文件卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, schemaFilePath, false); // 调用SchemaLoader.unload方法,不删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
  }

  @Test
  public void
      unload_WithConfigFileAndNullSchemaFileWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和null schema文件卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, (Path) null, true); // 调用SchemaLoader.unload方法,schema文件路径为null,删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
  }

  @Test
  public void
      unload_WithConfigFileAndNullSchemaFileWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和null schema文件卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, (Path) null, false); // 调用SchemaLoader.unload方法,schema文件路径为null,不删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
  }

  @Test
  public void
      unload_WithConfigFileAndSerializedSchemaJsonWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和序列化schema JSON卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, SERIALIZED_SCHEMA_JSON, true); // 调用SchemaLoader.unload方法,使用序列化的schema JSON,删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
  }

  @Test
  public void
      unload_WithConfigFileAndSerializedSchemaJsonWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和序列化schema JSON卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, SERIALIZED_SCHEMA_JSON, false); // 调用SchemaLoader.unload方法,使用序列化的schema JSON,不删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
  }

  @Test
  public void
      unload_WithConfigFileAndNullSerializedSchemaJsonWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和null序列化schema JSON卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, (String) null, true); // 调用SchemaLoader.unload方法,序列化schema JSON为null,删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
  }

  @Test
  public void
      unload_WithConfigFileAndNullSerializedSchemaJsonWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件和null序列化schema JSON卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configFilePath, (String) null, false); // 调用SchemaLoader.unload方法,序列化schema JSON为null,不删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
  }

  @Test
  public void
      unload_WithConfigPropertiesAndSchemaFileWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和schema文件卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, schemaFilePath, true); // 调用SchemaLoader.unload方法,使用配置属性对象,删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
  }

  @Test
  public void
      unload_WithConfigPropertiesAndSchemaFileWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和schema文件卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, schemaFilePath, false); // 调用SchemaLoader.unload方法,使用配置属性对象,不删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
  }

  @Test
  public void
      unload_WithConfigPropertiesAndNullSchemaFileWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和null schema文件卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, (Path) null, true); // 调用SchemaLoader.unload方法,使用配置属性对象,schema文件路径为null,删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
  }

  @Test
  public void
      unload_WithConfigPropertiesAndNullSchemaFileWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和null schema文件卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, (Path) null, false); // 调用SchemaLoader.unload方法,使用配置属性对象,schema文件路径为null,不删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
  }

  @Test
  public void
      unload_WithConfigPropertiesAndSerializedSchemaJsonWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和序列化schema JSON卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, SERIALIZED_SCHEMA_JSON, true); // 调用SchemaLoader.unload方法,使用配置属性对象和序列化schema JSON,删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
  }

  @Test
  public void
      unload_WithConfigPropertiesAndSerializedSchemaJsonWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和序列化schema JSON卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, SERIALIZED_SCHEMA_JSON, false); // 调用SchemaLoader.unload方法,使用配置属性对象和序列化schema JSON,不删除协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
  }

  @Test
  public void
      unload_WithConfigPropertiesAndNullSerializedSchemaJsonWithDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和null序列化schema JSON卸载,删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, (String) null, true); // 调用SchemaLoader.unload方法,使用配置属性对象,序列化schema JSON为null,删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法被调用
  }

  @Test
  public void
      unload_WithConfigPropertiesAndNullSerializedSchemaJsonWithoutDeleteCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和null序列化schema JSON卸载,不删除协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.unload(configProperties, (String) null, false); // 调用SchemaLoader.unload方法,使用配置属性对象,序列化schema JSON为null,不删除协调器表

    // Assert
    verify(parser, never()).parse(); // 验证parser的parse方法未被调用
    verify(operator).deleteTables(anyList()); // 验证operator的deleteTables方法被调用
    verify(operator, never()).dropCoordinatorTables(); // 验证operator的dropCoordinatorTables方法未被调用
  }

  @Test
  public void
      repairAll_WithConfigFilePathAndSerializedSchemaAndDoRepairCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件路径和序列化schema修复所有,修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configFilePath, SERIALIZED_SCHEMA_JSON, options, true); // 调用SchemaLoader.repairAll方法,修复所有表包括协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator).repairCoordinatorTables(options); // 验证operator的repairCoordinatorTables方法被调用
  }

  @Test
  public void
      repairAll_WithConfigFilePathAndSerializedSchemaAndDoNotRepairCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件路径和序列化schema修复所有,不修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configFilePath, SERIALIZED_SCHEMA_JSON, options, false); // 调用SchemaLoader.repairAll方法,不修复协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator, never()).repairCoordinatorTables(anyMap()); // 验证operator的repairCoordinatorTables方法未被调用
  }

  @Test
  public void
      repairAll_WithConfigPropertiesAndSerializedSchemaAndDoRepairCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和序列化schema修复所有,修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configProperties, SERIALIZED_SCHEMA_JSON, options, true); // 调用SchemaLoader.repairAll方法,使用配置属性对象,修复所有表包括协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator).repairCoordinatorTables(options); // 验证operator的repairCoordinatorTables方法被调用
  }

  @Test
  public void
      repairAll_WithConfigPropertiesAndSerializedSchemaAndDoNotRepairCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和序列化schema修复所有,不修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configProperties, SERIALIZED_SCHEMA_JSON, options, false); // 调用SchemaLoader.repairAll方法,使用配置属性对象,不修复协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator, never()).repairCoordinatorTables(anyMap()); // 验证operator的repairCoordinatorTables方法未被调用
  }

  @Test
  public void
      repairAll_WithConfigPropertiesAndSchemaFilePathAndDoRepairCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和schema文件路径修复所有,修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configProperties, schemaFilePath, options, true); // 调用SchemaLoader.repairAll方法,使用配置属性对象和schema文件路径,修复所有表包括协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator).repairCoordinatorTables(options); // 验证operator的repairCoordinatorTables方法被调用
  }

  @Test
  public void
      repairAll_WithConfigPropertiesAndSchemaFilePathAndDoNotRepairCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和schema文件路径修复所有,不修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configProperties, schemaFilePath, options, false); // 调用SchemaLoader.repairAll方法,使用配置属性对象和schema文件路径,不修复协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator, never()).repairCoordinatorTables(anyMap()); // 验证operator的repairCoordinatorTables方法未被调用
  }

  @Test
  public void
      repairAll_WithConfigFilePathAndSchemaFilePathAndDoRepairCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件路径和schema文件路径修复所有,修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configFilePath, schemaFilePath, options, true); // 调用SchemaLoader.repairAll方法,使用配置文件路径和schema文件路径,修复所有表包括协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator).repairCoordinatorTables(options); // 验证operator的repairCoordinatorTables方法被调用
  }

  @Test
  public void
      repairAll_WithConfigFilePathAndSchemaFilePathAndDoNotRepairCoordinatorTables_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件路径和schema文件路径修复所有,不修复协调器表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.repairAll(configFilePath, schemaFilePath, options, false); // 调用SchemaLoader.repairAll方法,使用配置文件路径和schema文件路径,不修复协调器表

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).repairNamespaces(anyList()); // 验证operator的repairNamespaces方法被调用
    verify(operator).repairTables(anyList()); // 验证operator的repairTables方法被调用
    verify(operator, never()).repairCoordinatorTables(anyMap()); // 验证operator的repairCoordinatorTables方法未被调用
  }

  @Test
  public void
      alterTables_WithConfigFilePathAndSerializedSchema_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件路径和序列化schema修改表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.alterTables(configFilePath, SERIALIZED_SCHEMA_JSON, options); // 调用SchemaLoader.alterTables方法,使用配置文件路径和序列化schema

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).alterTables(anyList(), anyMap()); // 验证operator的alterTables方法被调用
  }

  @Test
  public void
      alterTable_WithConfigPropertiesAndSerializedSchema_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和序列化schema修改表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.alterTables(configProperties, SERIALIZED_SCHEMA_JSON, options); // 调用SchemaLoader.alterTables方法,使用配置属性和序列化schema

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).alterTables(anyList(), anyMap()); // 验证operator的alterTables方法被调用
  }

  @Test
  public void alterTables_WithConfigFilePathAndSchemaFilePath_ShouldCallParserAndOperatorProperly()
      throws Exception { // 测试:使用配置文件路径和schema文件路径修改表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.alterTables(configFilePath, schemaFilePath, options); // 调用SchemaLoader.alterTables方法,使用配置文件路径和schema文件路径

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).alterTables(anyList(), anyMap()); // 验证operator的alterTables方法被调用
  }

  @Test
  public void alterTable_WithConfigPropertiesAndSchemaFilePath_ShouldCallParserAndOperatorProperly()
      throws Exception { // 测试:使用配置属性和schema文件路径修改表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.alterTables(configProperties, schemaFilePath, options); // 调用SchemaLoader.alterTables方法,使用配置属性和schema文件路径

    // Assert
    verify(parser).parse(); // 验证parser的parse方法被调用
    verify(operator).alterTables(anyList(), anyMap()); // 验证operator的alterTables方法被调用
  }

  @Test
  public void
      importTable_WithConfigPropertiesAndSerializedSchema_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和序列化schema导入表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.importTables(configProperties, SERIALIZED_SCHEMA_JSON, options); // 调用SchemaLoader.importTables方法,使用配置属性和序列化schema

    // Assert
    verify(importSchemaParser).parse(); // 验证importSchemaParser的parse方法被调用
    verify(operator).importTables(anyList()); // 验证operator的importTables方法被调用
  }

  @Test
  public void
      importTable_WithConfigFilePathAndSerializedSchema_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置文件路径和序列化schema导入表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.importTables(configFilePath, SERIALIZED_SCHEMA_JSON, options); // 调用SchemaLoader.importTables方法,使用配置文件路径和序列化schema

    // Assert
    verify(importSchemaParser).parse(); // 验证importSchemaParser的parse方法被调用
    verify(operator).importTables(anyList()); // 验证operator的importTables方法被调用
  }

  @Test
  public void
      importTable_WithConfigPropertiesAndSchemaFilePath_ShouldCallParserAndOperatorProperly()
          throws Exception { // 测试:使用配置属性和schema文件路径导入表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.importTables(configProperties, schemaFilePath, options); // 调用SchemaLoader.importTables方法,使用配置属性和schema文件路径

    // Assert
    verify(importSchemaParser).parse(); // 验证importSchemaParser的parse方法被调用
    verify(operator).importTables(anyList()); // 验证operator的importTables方法被调用
  }

  @Test
  public void importTable_WithConfigFilePathAndSchemaFilePath_ShouldCallParserAndOperatorProperly()
      throws Exception { // 测试:使用配置文件路径和schema文件路径导入表时是否正确调用parser和operator
    // Arrange

    // Act
    SchemaLoader.importTables(configFilePath, schemaFilePath, options); // 调用SchemaLoader.importTables方法,使用配置文件路径和schema文件路径

    // Assert
    verify(importSchemaParser).parse(); // 验证importSchemaParser的parse方法被调用
    verify(operator).importTables(anyList()); // 验证operator的importTables方法被调用
  }

  @Test
  public void upgrade_WithConfigProperties_ShouldCallOperatorProperly() throws Exception { // 测试:使用配置属性升级时是否正确调用operator
    // Arrange

    // Act
    SchemaLoader.upgrade(configProperties, options); // 调用SchemaLoader.upgrade方法,使用配置属性

    // Assert
    verify(operator).upgrade(options); // 验证operator的upgrade方法被调用
  }

  @Test
  public void upgrade_WithConfigFilePath_ShouldCallOperatorProperly() throws Exception { // 测试:使用配置文件路径升级时是否正确调用operator
    // Arrange

    // Act
    SchemaLoader.upgrade(configFilePath, options); // 调用SchemaLoader.upgrade方法,使用配置文件路径

    // Assert
    verify(operator).upgrade(options); // 验证operator的upgrade方法被调用
  }
}