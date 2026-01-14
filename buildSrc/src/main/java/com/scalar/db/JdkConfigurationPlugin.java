package com.scalar.db;

import java.util.Objects;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.testing.Test;
import org.gradle.jvm.toolchain.JavaLanguageVersion;
import org.gradle.jvm.toolchain.JavaToolchainService;
import org.gradle.jvm.toolchain.JvmVendorSpec;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plugin configuring all tasks and integration test tasks to use a given JDK defined by the
 * following Gradle project properties:
 *
 * <ul>
 *   <li>`javaVersion` : configure all Java-related tasks to use the given JDK version.
 *   <li>`javaVendor` : configure all Java-related tasks to use the given JDK vendor. Setting this
 *       property also requires setting the `javaVersion` property.
 *   <li>`integrationTestJavaRuntimeVersion` : configure all test tasks name starting with
 *       "integrationTest" to run with the given JDK version.
 *   <li>`integrationTestJavaRuntimeVendor` : configure all test tasks name starting with
 *       "integrationTest" to run with the given JDK vendor. Setting this property also requires
 *       setting the `integrationTestJavaRuntimeVersion` property.
 * </ul>
 *
 * <p>Usage example using the CLI:
 *
 * <p>1. To use JDK 11 (amazon) for all Java tasks including integration tests
 *
 * <pre><code>
 *   gradle integrationTestJdbc -PjavaVersion=11 -PjavaVendor=amazon
 * </code></pre>
 *
 * <p>2. To use JDK 11 (amazon) for all Java tasks while having integration test use JDK 17
 * (microsoft)
 *
 * <pre><code>
 *   gradle integrationTestJdbc -PjavaVersion=11 -PjavaVendor=amazon -PintegrationTestJavaRuntimeVersion=17 -PintegrationTestJavaRuntimeVendor=microsoft
 * </code></pre>
 */
public class JdkConfigurationPlugin implements Plugin<Project> { // Gradle插件类，用于配置所有Java任务和集成测试任务使用指定的JDK版本和供应商

  private static final Logger logger = LoggerFactory.getLogger(JdkConfigurationPlugin.class); // 日志记录器，用于输出插件配置过程中的调试信息

  private static final String JAVA_VERSION_PROP = "javaVersion"; // Gradle项目属性名，用于指定所有Java任务的JDK版本
  private static final String JAVA_VENDOR_PROP = "javaVendor"; // Gradle项目属性名，用于指定所有Java任务的JDK供应商
  private static final String INTEGRATION_TEST_JAVA_RUNTIME_VERSION_PROP = // Gradle项目属性名，用于指定集成测试任务的JDK运行时版本
      "integrationTestJavaRuntimeVersion";
  private static final String INTEGRATION_TEST_JAVA_RUNTIME_VENDOR_PROP = // Gradle项目属性名，用于指定集成测试任务的JDK运行时供应商
      "integrationTestJavaRuntimeVendor";

  @Nullable private JavaLanguageVersion javaVersion; // 存储从Gradle属性解析出的Java语言版本，用于所有Java任务的JDK配置
  @Nullable private JvmVendorSpec javaVendor; // 存储从Gradle属性解析出的JVM供应商规范，用于所有Java任务的JDK配置
  @Nullable private JavaLanguageVersion integrationTestJavaVersion; // 存储从Gradle属性解析出的集成测试Java语言版本
  @Nullable private JvmVendorSpec integrationTestJavaVendor; // 存储从Gradle属性解析出的集成测试JVM供应商规范

  @Override
  public void apply(@NotNull Project project) { // 插件应用入口方法，配置项目的JDK设置
    parseIntegrationTestInputProperties(project); // 解析Gradle项目属性，获取JDK版本和供应商配置
    validateInput(); // 验证输入参数的合法性，确保供应商配置必须有对应的版本配置
    configureJdkForAllJavaTasks(project); // 为所有Java相关任务配置JDK版本和供应商
    configureJdkForIntegrationTestTasks(project); // 为集成测试任务配置独立的JDK版本和供应商
  }

  private void configureJdkForAllJavaTasks(Project project) { // 配置所有Java任务使用的JDK版本和供应商
    JavaPluginExtension javaPlugin = project.getExtensions().getByType(JavaPluginExtension.class); // 获取项目的Java插件扩展
    if (javaVersion == null) { // 如果未通过属性指定JDK版本
      // When the JDK is not set explicitly with the `javaVersion` property, this ensures the
      // project is compiled to Java 8 bytecode
      javaPlugin.setSourceCompatibility(JavaLanguageVersion.of(8)); // 设置源代码兼容性为Java 8，确保编译为Java 8字节码
      javaPlugin.setTargetCompatibility(JavaLanguageVersion.of(8)); // 设置目标兼容性为Java 8，确保生成的字节码可在Java 8上运行
    } else { // 如果通过属性指定了JDK版本
      javaPlugin.getToolchain().getLanguageVersion().set(javaVersion); // 设置工具链的语言版本为指定的JDK版本
      logger.debug("Configure to use JDK {} for Java tasks", javaVersion); // 记录调试日志，显示配置的JDK版本
    }
    if (javaVendor != null) { // 如果通过属性指定了JDK供应商
      javaPlugin.getToolchain().getVendor().set(javaVendor); // 设置工具链的供应商为指定的JVM供应商
      logger.debug("Configure to use JDK from {} vendor for Java tasks", javaVendor); // 记录调试日志，显示配置的JDK供应商
    }
  }

  private void configureJdkForIntegrationTestTasks(Project project) { // 配置集成测试任务使用的JDK版本和供应商
    if (integrationTestJavaVersion == null) { // 如果未指定集成测试的JDK版本
      return; // 直接返回，使用默认配置
    }
    project
        .getTasks() // 获取项目的所有任务
        .withType(Test.class) // 筛选出测试类型的任务
        .matching(testTask -> testTask.getName().startsWith("integrationTest")) // 匹配名称以"integrationTest"开头的任务
        .configureEach( // 对每个匹配的集成测试任务进行配置
            integrationTestTask -> // 配置单个集成测试任务
                integrationTestTask
                    .getJavaLauncher() // 获取任务的Java启动器配置
                    .set( // 设置Java启动器
                        getJavaToolchainService(project) // 获取Java工具链服务
                            .launcherFor( // 创建Java启动器
                                config -> { // 配置启动器的参数
                                  config.getLanguageVersion().set(integrationTestJavaVersion); // 设置语言版本为集成测试指定的JDK版本
                                  logger.debug( // 记录调试日志
                                      "Configure task '{}' to use JDK version {}", // 日志消息模板
                                      integrationTestTask.getName(), // 任务名称
                                      integrationTestJavaVersion); // JDK版本
                                  if (integrationTestJavaVendor != null) { // 如果指定了集成测试的JDK供应商
                                    config.getVendor().set(integrationTestJavaVendor); // 设置供应商
                                    logger.debug( // 记录调试日志
                                        "Configure task '{}' to use {} JDK vendor", // 日志消息模板
                                        integrationTestTask.getName(), // 任务名称
                                        integrationTestJavaVendor); // JDK供应商
                                  }
                                })));
  }

  private void parseIntegrationTestInputProperties(Project project) { // 解析Gradle项目属性，获取JDK版本和供应商配置
    parseVersionInputProperty(project, JAVA_VERSION_PROP, (version) -> javaVersion = version); // 解析javaVersion属性，设置全局Java版本
    parseVendorInputProperty(project, JAVA_VENDOR_PROP, (vendor) -> javaVendor = vendor); // 解析javaVendor属性，设置全局Java供应商
    parseVersionInputProperty( // 解析集成测试JDK版本属性
        project,
        INTEGRATION_TEST_JAVA_RUNTIME_VERSION_PROP,
        (version) -> integrationTestJavaVersion = version); // 设置集成测试使用的Java版本
    parseVendorInputProperty( // 解析集成测试JDK供应商属性
        project,
        INTEGRATION_TEST_JAVA_RUNTIME_VENDOR_PROP,
        (vendor) -> integrationTestJavaVendor = vendor); // 设置集成测试使用的Java供应商
  }

  private void validateInput() { // 验证输入参数的合法性
    if (javaVersion == null && javaVendor != null) { // 如果设置了Java供应商但未设置Java版本
      throw new IllegalArgumentException( // 抛出非法参数异常
          "Setting the '" // 异常消息开始
              + JAVA_VENDOR_PROP // Java供应商属性名
              + "' Gradle project property also requires setting the '" // 提示需要同时设置
              + JAVA_VERSION_PROP // Java版本属性名
              + "' property."); // 异常消息结束
    }
    if (integrationTestJavaVersion == null && integrationTestJavaVendor != null) { // 如果设置了集成测试供应商但未设置集成测试版本
      throw new IllegalArgumentException( // 抛出非法参数异常
          "Setting the '" // 异常消息开始
              + INTEGRATION_TEST_JAVA_RUNTIME_VENDOR_PROP // 集成测试供应商属性名
              + "' Gradle project property also requires setting the '" // 提示需要同时设置
              + INTEGRATION_TEST_JAVA_RUNTIME_VERSION_PROP // 集成测试版本属性名
              + "' property."); // 异常消息结束
    }
  }

  private void parseVersionInputProperty( // 解析版本类型的Gradle属性
      Project project, String property, Consumer<JavaLanguageVersion> attributeSetter) { // 项目、属性名、属性设置器
    if (project.hasProperty(property)) { // 如果项目包含指定的属性
      attributeSetter.accept(JavaLanguageVersion.of(Objects.toString(project.property(property)))); // 将属性值转换为JavaLanguageVersion并设置
    }
  }

  private void parseVendorInputProperty( // 解析供应商类型的Gradle属性
      Project project, String property, Consumer<JvmVendorSpec> attributeSetter) { // 项目、属性名、属性设置器
    if (!project.getRootProject().hasProperty(property)) { // 如果根项目不包含指定的属性
      return; // 直接返回
    }
    String propertyValue = Objects.toString(project.property(property)); // 获取属性值并转换为字符串
    switch (propertyValue) { // 根据属性值进行分支处理
      case "corretto": // 如果属性值为corretto
        attributeSetter.accept(JvmVendorSpec.AMAZON); // 设置为Amazon供应商
        break;
      case "temurin": // 如果属性值为temurin
        attributeSetter.accept(JvmVendorSpec.ADOPTIUM); // 设置为Adoptium供应商
        break;
      default: // 其他情况
        attributeSetter.accept(JvmVendorSpec.matching(propertyValue)); // 使用匹配模式设置供应商
    }
  }

  private @NotNull JavaToolchainService getJavaToolchainService(Project project) { // 获取项目的Java工具链服务
    return project.getExtensions().getByType(JavaToolchainService.class); // 从项目扩展中获取JavaToolchainService实例
  }
}