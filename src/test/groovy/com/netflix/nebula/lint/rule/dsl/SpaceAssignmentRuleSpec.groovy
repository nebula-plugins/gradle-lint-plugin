package com.netflix.nebula.lint.rule.dsl

import com.netflix.nebula.lint.BaseIntegrationTestKitSpec
import spock.lang.Ignore
import spock.lang.PendingFeature
import spock.lang.Subject

@Subject(SpaceAssignmentRule)
class SpaceAssignmentRuleSpec extends BaseIntegrationTestKitSpec {

    def 'keeps fluent version catalog alias versions and still fixes project version assignment'() {
        gradleVersion = '9.9.2'
        buildFile << """
            plugins {
                id 'version-catalog'
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            version '1.0'

            catalog {
                versionCatalog {
                    library('example-library', 'org.example', 'example-library').version('latest.release')
                }
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains("version = '1.0'")
        buildFile.text.contains("library('example-library', 'org.example', 'example-library').version('latest.release')")
        !buildFile.text.contains("library('example-library', 'org.example', 'example-library').version =")

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    def 'does not rewrite deprecated varargs methods such as artifactUrls into an assignment'() {
        gradleVersion = '9.6.1'
        buildFile << """
            plugins {
                id 'java'
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            repositories {
                maven {
                    url "https://example.com"
                    artifactUrls 'https://example.com/jars'
                }
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains('url = "https://example.com"')
        buildFile.text.contains("artifactUrls 'https://example.com/jars'")
        !buildFile.text.contains('artifactUrls =')

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    def 'fixes space assignment of testLogging properties, including nested log level blocks'() {
        gradleVersion = '9.6.1'
        buildFile << """
            plugins {
                id 'java'
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            test {
                testLogging {
                    showExceptions true
                    exceptionFormat "full"
                    showStandardStreams true
                    events "passed", "failed"
                    debug {
                        exceptionFormat "short"
                    }
                }
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains('showExceptions = true')
        buildFile.text.contains('exceptionFormat = "full"')
        buildFile.text.contains('showStandardStreams = true')
        buildFile.text.contains('exceptionFormat = "short"')
        buildFile.text.contains('events "passed", "failed"')
        !buildFile.text.contains('events =')

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    def 'fixes space assignment of properties set in blocks configuring a task by its name'() {
        gradleVersion = '9.6.1'
        buildFile << """
            plugins {
                id 'java'
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            test {
                maxHeapSize '512m'
            }

            jar {
                zip64 true
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains("maxHeapSize = '512m'")
        buildFile.text.contains('zip64 = true')

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    def 'fixes space assignment of properties set on a custom extension'() {
        gradleVersion = '9.6.1'
        buildFile << """
            plugins {
                id 'java'
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            class QualityExtension {
                boolean enforce = true
            }
            extensions.create('quality', QualityExtension)

            quality {
                enforce false
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains('enforce = false')

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    def 'fixes space assignment inside an exec spec configured from doLast'() {
        gradleVersion = '9.6.1'
        buildFile << """
            import javax.inject.Inject
            import org.gradle.process.ExecOperations

            plugins {
                id 'java'
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            interface Injected {
                @Inject ExecOperations getExecOps()
            }

            def injected = objects.newInstance(Injected)
            tasks.register('runCommand') {
                doLast {
                    injected.execOps.exec {
                        workingDir projectDir
                        ignoreExitValue true
                        commandLine 'echo', 'hello'
                    }
                }
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains('ignoreExitValue = true')
        buildFile.text.contains('workingDir projectDir')
        buildFile.text.contains("commandLine 'echo', 'hello'")

        and:
        runTasks('runCommand', '--warning-mode', 'none', '--no-configuration-cache')
    }

    @PendingFeature(reason = 'settings scripts are not analyzed by the lint rules. This may be in scope some day.')
    def 'fixes space assignment in a repository declared under pluginManagement in settings'() {
        gradleVersion = '9.6.1'
        settingsFile.text = """
            pluginManagement {
                repositories {
                    maven {
                        url 'https://example.com/plugins'
                    }
                }
            }
            rootProject.name = 'space-assignment-settings'
        """
        buildFile << """
            plugins {
                id 'java'
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        settingsFile.text.contains("url = 'https://example.com/plugins'")
    }

    def 'does not rewrite a call that is interpolated into a string'() {
        gradleVersion = '9.6.1'
        buildFile << """
            plugins {
                id 'java'
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            def version(String module) { '1.0' }

            dependencies {
                implementation "org.example:lib:\${version('org.example:lib')}"
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains("\${version('org.example:lib')}")
        !buildFile.text.contains('version =')

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    def 'does not rewrite a call that is an operand of another expression'() {
        gradleVersion = '9.6.1'
        buildFile << """
            plugins {
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            tasks.register('collect') {
                def collected = []
                collected << project.property('name')
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains("collected << project.property('name')")
        !buildFile.text.contains('property =')

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    def 'does not rewrite a static method call'() {
        gradleVersion = '9.6.1'
        buildFile << """
            import org.gradle.util.GradleVersion

            plugins {
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            if (GradleVersion.current() >= GradleVersion.version('8.0')) {
                println 'recent gradle'
            }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains("GradleVersion.version('8.0')")
        !buildFile.text.contains('version =')

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    def 'rewrites only the call when the same name appears earlier on the line'() {
        gradleVersion = '9.6.1'
        buildFile << """
            plugins {
                id 'nebula.lint'
            }
            gradleLint.rules = ['space-assignment']

            tasks.register('description') { description 'Describes the task' }
        """

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains("tasks.register('description') { description = 'Describes the task' }")

        and:
        runTasks('help', '--warning-mode', 'none')
    }

    @Ignore("This should happen before Gradle 9.x")
    def 'reports and fixes a violation if space assignment syntax is used - simple cases'() {
        buildFile << """
            import java.util.regex.Pattern;
            import org.gradle.internal.SystemProperties;
            
            plugins {
                id 'java'
                id 'nebula.lint'
            }
            
            println(file("text"))
            getRepositories().gradlePluginPortal()
            
            buildDir file("out")
            
            repositories {
                'hello'
                maven {
                    url "https://example.com"
                }
                maven {
                    url("https://example2.com")
                }
                maven {
                    url = "https://another.example.com"
                }
                maven { url "https://another.example2.com" }
                maven { url 'https://repo.spring.io/milestone' }
             }
            
            java {
                sourceCompatibility JavaVersion.VERSION_1_8
            }
            gradleLint.rules = ['space-assignment']
            println(Pattern.quote("test"))
            SystemProperties i = SystemProperties.getInstance()
            i.getJavaIoTmpDir()
            
            group 'com.netflix.test'
            
            subprojects {
                group 'com.netflix.test'
            }
            
            allprojects {
                group 'com.netflix.test'
            }
            
            def matcher = ("test" =~ /ab[d|f]/)
            if (matcher.find()) {
                def x = matcher.group(1).replace(".", "/")
            }
            tasks.register('hello') {
              doLast {
                    if (matcher.find()) {
                    def x = matcher.group(1).replace(".", "/")
                }
              }
            }            
        """

        when:
        def result = runTasks('autoLintGradle', '--warning-mode', 'none')

        then:
        result.output.contains("9 problems (0 errors, 9 warnings)")

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none', '--no-configuration-cache')

        then:
        buildFile.text.contains('buildDir = file("out")')
        buildFile.text.contains('url = "https://example.com"')
        buildFile.text.contains('url =("https://example2.com")')
        buildFile.text.contains('maven { url = "https://another.example2.com" }')
        !buildFile.text.contains('maven { maven { url = "https://another.example2.com" } }')
        buildFile.text.contains('sourceCompatibility = JavaVersion.VERSION_1_8')
        buildFile.text.contains('group = \'com.netflix.test\'')
        !buildFile.text.contains('group \'com.netflix.test\'')
        buildFile.text.contains('matcher.group(1)')
        !buildFile.text.contains('matcher.group = (1)')

        and:
        runTasks('help')
    }

    @Ignore("This should happen before Gradle 9.x")
    def 'reports and fixes a violation if space assignment syntax is used in some complex cases'() {
        buildFile << """
            plugins {
                id 'nebula.lint'
                id 'java'
            }
            gradleLint.rules = ['space-assignment']

            java {
                toolchain {
                    languageVersion = JavaLanguageVersion.of(11)
                    sourceCompatibility JavaVersion.VERSION_1_8 // wrong level, should be in java block
                }
            }

            tasks.withType(JavaCompile) {
                description "Compiles the Java source"
                options.forkOptions { 
                    tempDir "temp"
                }
                doLast {
                    repositories {
                        maven {
                            url "https://example3.com"
                        }
                    }
                }
            }
            tasks.configureEach { // an action on DomainObjectCollection
                group "pew pew"
            }
            tasks.withType(JavaCompile).configureEach {
                options.forkOptions { 
                    tempDir "wololo" // not supported since it's hard
                }
            }
            task(t3) {
                description "t3"
            }
            task t6 {
                description "t6"
            }
            task (t7, type: Wrapper){
                distributionPath "t7"
            }
            task t9(type: Wrapper){ // unsupported since it's a nested call (with "t9" as method name) and it's harder to detect it reliably
                distributionPath "t9"
            }
            task ("t300", type: Wrapper){
                distributionPath "t300"
            }
            tasks.create([name: 't15']) {
                description "t15"
            }
            tasks.create('t18', Wrapper) {
               distributionPath "t18"
            }
            tasks.register('t22', Wrapper) {
               distributionPath "t22"
            }
        """

        when:
        def result = runTasks('autoLintGradle', '--warning-mode', 'none')

        then:
        result.output.contains("12 problems (0 errors, 12 warnings)")

        when:
        runTasks('fixLintGradle', '--warning-mode', 'none')

        then:
        buildFile.text.contains('description = "Compiles the Java source"')
        buildFile.text.contains('tempDir = "temp"')
        buildFile.text.contains('url = "https://example3.com"')
        buildFile.text.contains('sourceCompatibility = JavaVersion.VERSION_1_8')
        buildFile.text.contains('group = "pew pew"')
        //buildFile.text.contains('tempDir = "wololo"') //not supported
        buildFile.text.contains('description = "t3"')
        buildFile.text.contains('description = "t6"')
        buildFile.text.contains('distributionPath = "t7"')
        // buildFile.text.contains('distributionPath = "t9"')  //not supported
        buildFile.text.contains('distributionPath = "t300"')
        buildFile.text.contains('description = "t15"')
        buildFile.text.contains('distributionPath = "t18"')
        buildFile.text.contains('distributionPath = "t22"')

        and:
        runTasks('help', '--warning-mode', 'none')
    }
}
