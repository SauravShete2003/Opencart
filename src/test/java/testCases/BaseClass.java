package testCases;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.Date;
import java.util.Properties;

import org.apache.commons.lang3.RandomStringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Platform;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Parameters;

public class BaseClass {
	public static WebDriver driver;
	public Logger logger;
	public Properties p;

	@BeforeClass(groups = { "Sanity", "Regression", "Master" })
	@Parameters({ "os", "browser" })
	public void setUp(String os, String br) throws IOException {
		logger = LogManager.getLogger(this.getClass());
		java.util.logging.Logger.getLogger("org.openqa.selenium.devtools.CdpVersionFinder")
				.setLevel(java.util.logging.Level.OFF);

		// Load config.properties from the classpath (src/test/resources), so it works
		// the same in Eclipse, Maven and Jenkins, whatever the working directory is.
		p = new Properties();
		try (InputStream in = getClass().getClassLoader().getResourceAsStream("config.properties")) {
			if (in == null) {
				throw new IOException("config.properties not found in src/test/resources");
			}
			p.load(in);
		}

		String env = p.getProperty("execution_env", "local").trim();
		boolean headless = Boolean.parseBoolean(p.getProperty("headless", "false").trim());

		if (env.equalsIgnoreCase("remote")) {
			// Grid URL comes from config.properties, so you never hardcode an IP in code.
			String gridUrl = p.getProperty("gridURL", "http://localhost:4444/wd/hub").trim();
			Capabilities capabilities = buildRemoteCapabilities(os, br);
			driver = new RemoteWebDriver(new URL(gridUrl), capabilities);

		} else if (env.equalsIgnoreCase("local")) {
			switch (br.toLowerCase()) {
			case "chrome":
				ChromeOptions chromeOptions = new ChromeOptions();
				if (headless) {
					chromeOptions.addArguments("--headless=new", "--window-size=1920,1080");
				}
				driver = new ChromeDriver(chromeOptions);
				break;
			case "edge":
				EdgeOptions edgeOptions = new EdgeOptions();
				if (headless) {
					edgeOptions.addArguments("--headless=new", "--window-size=1920,1080");
				}
				driver = new EdgeDriver(edgeOptions);
				break;
			case "firefox":
				FirefoxOptions firefoxOptions = new FirefoxOptions();
				if (headless) {
					firefoxOptions.addArguments("-headless", "--width=1920", "--height=1080");
				}
				driver = new FirefoxDriver(firefoxOptions);
				break;
			default:
				throw new IllegalArgumentException("Invalid browser name: " + br);
			}
		} else {
			throw new IllegalArgumentException("execution_env must be 'local' or 'remote'");
		}

		driver.manage().deleteAllCookies();
		driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));
		driver.manage().window().maximize();
		driver.get(p.getProperty("websiteURL"));
	}

	// Builds browser options for the Selenium Grid (Selenium 4 style, instead of
	// the old DesiredCapabilities).
	private Capabilities buildRemoteCapabilities(String os, String br) {
		Platform platform = toPlatform(os);

		switch (br.toLowerCase()) {
		case "chrome":
			ChromeOptions chromeOptions = new ChromeOptions();
			if (platform != null) {
				chromeOptions.setCapability("platformName", platform);
			}
			return chromeOptions;
		case "edge":
			EdgeOptions edgeOptions = new EdgeOptions();
			if (platform != null) {
				edgeOptions.setCapability("platformName", platform);
			}
			return edgeOptions;
		case "firefox":
			FirefoxOptions firefoxOptions = new FirefoxOptions();
			if (platform != null) {
				firefoxOptions.setCapability("platformName", platform);
			}
			return firefoxOptions;
		default:
			throw new IllegalArgumentException("No matching browser: " + br);
		}
	}

	// Docker Selenium nodes run on Linux, so use os=Linux in your suite XML for
	// Docker Grid runs. Use os=Any to let the Grid pick any matching node.
	private Platform toPlatform(String os) {
		switch (os.toLowerCase()) {
		case "windows":
			return Platform.WIN11;
		case "mac":
			return Platform.MAC;
		case "linux":
			return Platform.LINUX;
		case "any":
			return null;
		default:
			throw new IllegalArgumentException("No matching os: " + os);
		}
	}

	@AfterClass(alwaysRun = true, groups = { "Sanity", "Regression", "Master" })
	public void tearDown() {
		if (driver != null) {
			driver.quit();
			driver = null;
		}
	}

	public String randomString() {
		return RandomStringUtils.randomAlphabetic(5);
	}

	// Now returns digits only (before, it returned letters and digits).
	public String randomNumber() {
		return RandomStringUtils.randomNumeric(10);
	}

	public String randomAlphabate() {
		String generatedString = RandomStringUtils.randomAlphabetic(3);
		String generatedNumber = RandomStringUtils.randomAlphanumeric(3);
		return (generatedNumber + "*" + generatedString);
	}

	public String captureScreen(String tname) {
		// HH = 24 hour clock (hh was 12 hour, which can repeat names)
		String timeStamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());

		TakesScreenshot takesScreenShot = (TakesScreenshot) driver;
		File sourceFile = takesScreenShot.getScreenshotAs(OutputType.FILE);

		// Adds the .png extension and creates the screenshots folder if it is missing.
		Path targetPath = Paths.get(System.getProperty("user.dir"), "screenshots", tname + "_" + timeStamp + ".png");
		try {
			Files.createDirectories(targetPath.getParent());
			Files.copy(sourceFile.toPath(), targetPath, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new RuntimeException("Could not save screenshot: " + targetPath, e);
		}
		return targetPath.toString();
	}
}