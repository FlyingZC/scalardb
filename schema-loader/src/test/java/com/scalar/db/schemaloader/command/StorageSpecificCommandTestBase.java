package com.scalar.db.schemaloader.command; // 定义包路径，该包包含各种schema加载器命令类

import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.Mockito.doReturn; // 导入Mockito的doReturn方法，用于模拟方法返回值
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法，用于创建部分模拟对象

import com.scalar.db.schemaloader.SchemaOperator; // 导入SchemaOperator接口，用于执行schema操作
import com.scalar.db.schemaloader.SchemaParser; // 导入SchemaParser接口，用于解析schema定义
import java.io.PrintWriter; // 导入PrintWriter类，用于向字符输出流打印格式化表示
import java.io.StringWriter; // 导入StringWriter类，用于收集字符到字符串缓冲区
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mockito注解
import picocli.CommandLine; // 导入picocli库的CommandLine类，用于解析命令行参数

public abstract class StorageSpecificCommandTestBase { // 抽象测试基类，为特定存储命令提供通用测试基础设施和Mock对象配置

  @Mock protected SchemaParser parser; // 模拟的SchemaParser对象，用于在测试中模拟schema解析行为
  @Mock protected SchemaOperator operator; // 模拟的SchemaOperator对象，用于在测试中模拟schema操作行为
  protected StorageSpecificCommand command; // 被测试的StorageSpecificCommand实例，由子类提供具体实现
  protected CommandLine commandLine; // picocli的CommandLine实例，用于在测试中解析和执行命令
  protected StringWriter stringWriter; // StringWriter实例，用于捕获命令行输出以便在测试中验证

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试设置方法，初始化Mock对象和命令行环境
    MockitoAnnotations.openMocks(this).close(); // 初始化当前类中所有带有@Mock注解的字段为模拟对象

    // Arrange // 测试准备阶段注释
    command = spy(getCommand()); // 使用spy包装命令对象，以便可以模拟部分方法同时保留真实行为
    doReturn(parser).when(command).getSchemaParser(any()); // 模拟getSchemaParser方法返回模拟的parser对象，无论传入什么参数
    doReturn(operator).when(command).getSchemaOperator(any()); // 模拟getSchemaOperator方法返回模拟的operator对象，无论传入什么参数

    commandLine = new CommandLine(command); // 创建picocli的CommandLine实例，包装被测试的命令对象
    setCommandLineOutput(); // 配置命令行的输出流以捕获输出
  }

  protected abstract StorageSpecificCommand getCommand(); // 抽象方法，由子类实现返回具体的StorageSpecificCommand实例

  private void setCommandLineOutput() { // 私有方法，配置命令行的标准输出和错误输出流
    stringWriter = new StringWriter(); // 创建StringWriter实例用于捕获输出
    PrintWriter printWriter = new PrintWriter(stringWriter); // 基于StringWriter创建PrintWriter，支持格式化输出
    commandLine.setOut(printWriter); // 设置命令行的标准输出流为printWriter，以便捕获输出
    commandLine.setErr(printWriter); // 设置命令行的错误输出流为printWriter，以便捕获错误信息
  }
}
