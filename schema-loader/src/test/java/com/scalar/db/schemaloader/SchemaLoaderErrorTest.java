package com.scalar.db.schemaloader; // Schema加载器测试包,包含SchemaLoaderError的单元测试

import java.util.Arrays; // 导入Arrays工具类,用于处理数组和流操作
import org.assertj.core.api.Assertions; // 导入AssertJ断言库,用于编写更清晰的测试断言
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解,标识测试方法

public class SchemaLoaderErrorTest { // Schema加载器错误测试类,用于验证SchemaLoaderError枚举类的正确性,属于scalardb框架的schema-loader模块的测试部分,确保错误代码的唯一性和完整性

  @Test // 测试方法注解,标识该方法为JUnit5测试用例
  public void checkDuplicateErrorCode() { // 检查重复错误代码测试方法,验证SchemaLoaderError枚举中所有错误代码的唯一性,防止错误代码重复导致错误追踪混乱
    Assertions.assertThat( // 使用AssertJ断言开始断言链,验证后续条件
            Arrays.stream(SchemaLoaderError.values()) // 获取SchemaLoaderError枚举的所有值并转换为流,用于遍历所有错误类型
                .map(SchemaLoaderError::buildCode)) // 将每个错误枚举值映射为其错误代码(buildCode方法会生成完整的错误代码字符串,如"DB-SCHEMA-LOADER-0000")
        .doesNotHaveDuplicates(); // 断言错误代码集合中不存在重复项,确保每个错误代码都是唯一的
  }
} // 类结束,该测试类通过确保错误代码的唯一性来维护scalardb框架错误处理系统的质量
