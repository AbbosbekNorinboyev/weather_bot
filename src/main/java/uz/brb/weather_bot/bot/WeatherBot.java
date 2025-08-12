package uz.brb.weather_bot.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import uz.brb.weather_bot.config.AuthUserConfig;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Primary
@Component(value = "weatherBot")
@RequiredArgsConstructor
public class WeatherBot extends TelegramLongPollingBot {
    private final AuthUserConfig authUserConfig;
    private final Button button;

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            String data = update.getMessage().getText();
            Long chatId = update.getMessage().getChatId();

            authUserConfig.saveAuthUser(update, chatId);

            if (data.equals("/start")) {
                sendStartMenu(chatId);
            }
        } else if (update.hasCallbackQuery()) {
            String data = update.getCallbackQuery().getData();
            Long chatId = update.getCallbackQuery().getMessage().getChatId();

            if (data.equals("GET_WEATHER")) {
                sendWeatherButton(chatId);
            } else if (data.equals("BACK_TO_START")) {
                sendStartMenu(chatId);
            } else if (data.startsWith("WEATHER_")) {
                String substring = data.substring(8);
                sendCurrentWeather(chatId, substring);
            } else if (data.equals("HISTORY")) {
                sendWeatherHistoryButton(chatId);
            } else if (data.startsWith("HISTORY_")) {
                String region = data.substring(8);
                sendHistoryWeather(chatId, region);
            }
        }
    }

    private void sendStartMenu(Long chatId) {
        SendMessage message = new SendMessage(chatId.toString(), "Assalomu alaykum! Quyidagilardan birini tanlang");
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        InlineKeyboardButton button1 = new InlineKeyboardButton("\uD83C\uDF10 Bugungi ob-havo malumotlari");
        button1.setCallbackData("GET_WEATHER");

        InlineKeyboardButton history = new InlineKeyboardButton("\uD83D\uDCC5 Ob-havo tarixi");
        history.setCallbackData("HISTORY");

        InlineKeyboardButton backButton = new InlineKeyboardButton("⬅️ Ortga");
        backButton.setCallbackData("BACK_TO_START");

        rows.add(List.of(button1));
        rows.add(List.of(history));
        rows.add(List.of(backButton));

        markup.setKeyboard(rows);
        message.setReplyMarkup(markup);
        executeTest(message);
    }

    private void sendHistoryWeather(Long chatId, String region) {
        try {
            String apiKey = "a9759539b8864d7ba10143257252801";
            String state = "Uzbekistan";
            List<String> locations = new ArrayList<>();
            locations.add(region);
            for (String location : locations) {
                String url = "http://api.weatherapi.com/v1/forecast.json?key=" + apiKey +
                        "&q=" + location + "&days=7";

                URL link = new URL(url);
                URLConnection urlConnection = link.openConnection();
                ((HttpURLConnection) urlConnection).setRequestMethod("GET");

                BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(urlConnection.getInputStream()));
                String inputLine;
                StringBuilder response = new StringBuilder();

                while ((inputLine = bufferedReader.readLine()) != null) {
                    response.append(inputLine);
                }
                bufferedReader.close();

                JSONObject responseWeather = new JSONObject(response.toString());
                String country = responseWeather.getJSONObject("location").getString("country");
                String name = responseWeather.getJSONObject("location").getString("region");
                double lat = responseWeather.getJSONObject("location").getDouble("lat");
                double lon = responseWeather.getJSONObject("location").getDouble("lon");

                for (int i = 0; i < 3; i++) {
                    JSONObject dayWeather = responseWeather
                            .getJSONObject("forecast")
                            .getJSONArray("forecastday")
                            .getJSONObject(i);
                    double tempC = dayWeather.getJSONObject("day").getDouble("avgtemp_c");
                    double minTempC = dayWeather.getJSONObject("day").getDouble("mintemp_c");
                    double maxTempC = dayWeather.getJSONObject("day").getDouble("maxtemp_c");
                    double windKph = dayWeather.getJSONObject("day").getDouble("maxwind_kph");
                    int cloud = dayWeather.getJSONObject("day").getInt("avghumidity");
                    String date = dayWeather.getString("date");
                    double precipMm = dayWeather.getJSONObject("day").getDouble("totalprecip_mm");
                    double rainChance = dayWeather.getJSONObject("day").getDouble("daily_chance_of_rain");

                    // Shamol yo'nalishi va tezligi (hour[0] dan olish mumkin)
                    JSONObject firstHour = dayWeather.getJSONArray("hour").getJSONObject(0);
                    String windDir = firstHour.getString("wind_dir");

                    // Quyosh chiqish/botish
                    String sunrise = dayWeather.getJSONObject("astro").getString("sunrise");
                    String sunset = dayWeather.getJSONObject("astro").getString("sunset");

                    // Tavsif
                    String conditionText = dayWeather.getJSONObject("day")
                            .getJSONObject("condition").getString("text");

                    if (country.equalsIgnoreCase(state)) {
                        String format = String.format(
                                "📅 Sana: %s\n" +
                                        "📍 %s, %s (%.2f, %.2f)\n" +
                                        "🌡 Harorat: %.1f°C (min: %.1f°C, max: %.1f°C)\n" +
                                        "💧 Namlik: %d%%\n" +
                                        "💨 Shamol: %.1f km/h, yo‘nalish: %s\n" +
                                        "☔ Yog‘ingarchilik ehtimoli: %.0f%% (%.1f mm)\n" +
                                        "🌅 Quyosh chiqishi: %s\n" +
                                        "🌇 Quyosh botishi: %s\n" +
                                        "📝 Tavsif: %s",
                                date,
                                name, country, lat, lon,
                                tempC, minTempC, maxTempC,
                                cloud,
                                windKph, windDir,
                                rainChance, precipMm,
                                sunrise,
                                sunset,
                                conditionText
                        );
                        sendText(chatId, format);
                    } else {
                        sendText(chatId, country + "❌ bu hudud '" + state + "' hududiga kirmaydi.");
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void sendWeatherHistoryButton(Long chatId) {
        SendMessage sendMessage = new SendMessage(chatId.toString(), "Assalomu alaykum! Quyidagilardan birini tanlang");
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        InlineKeyboardButton button1 = new InlineKeyboardButton("Toshkent");
        button1.setCallbackData("HISTORY_Toshkent");

        InlineKeyboardButton button2 = new InlineKeyboardButton("Namangan");
        button2.setCallbackData("HISTORY_NAMANGAN");

        InlineKeyboardButton button3 = new InlineKeyboardButton("Farg'ona");
        button3.setCallbackData("HISTORY_FERGANA");

        InlineKeyboardButton button4 = new InlineKeyboardButton("Andijon");
        button4.setCallbackData("HISTORY_ANDIJON");

        InlineKeyboardButton button5 = new InlineKeyboardButton("Sirdaryo");
        button5.setCallbackData("HISTORY_SIRDARYO");

        InlineKeyboardButton button6 = new InlineKeyboardButton("Jizzax");
        button6.setCallbackData("HISTORY_JIZZAX");

        InlineKeyboardButton button7 = new InlineKeyboardButton("Samarqand");
        button7.setCallbackData("HISTORY_SAMARQAND");

        InlineKeyboardButton button8 = new InlineKeyboardButton("Qashqadaryo");
        button8.setCallbackData("HISTORY_QASHQADARYO");

        InlineKeyboardButton button9 = new InlineKeyboardButton("Surxandaryo");
        button9.setCallbackData("HISTORY_SURXANDARYO");

        InlineKeyboardButton button10 = new InlineKeyboardButton("Navoiy");
        button10.setCallbackData("HISTORY_NAVOIY");

        InlineKeyboardButton button11 = new InlineKeyboardButton("Buxoro");
        button11.setCallbackData("HISTORY_BUXORO");

        InlineKeyboardButton button12 = new InlineKeyboardButton("Xiva");
        button12.setCallbackData("HISTORY_Khorezm");

        rows.add(List.of(button1, button2));
        rows.add(List.of(button3, button4));
        rows.add(List.of(button5, button6));
        rows.add(List.of(button7, button8));
        rows.add(List.of(button9, button10));
        rows.add(List.of(button11, button12));
        rows.addAll(button.getMainInlineMenu());

        markup.setKeyboard(rows);
        sendMessage.setReplyMarkup(markup);
        executeTest(sendMessage);
    }

    private void sendCurrentWeather(Long chatId, String region) {
        try {
            String apiKey = "a9759539b8864d7ba10143257252801";
            String state = "Uzbekistan";
            List<String> locations = new ArrayList<>();
            locations.add(region);
            for (String location : locations) {
                String url = "http://api.weatherapi.com/v1/forecast.json?key=" + apiKey + "&q=" + location + "," + state;

                URL link = new URL(url);
                URLConnection urlConnection = link.openConnection();
                ((HttpURLConnection) urlConnection).setRequestMethod("GET");

                BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(urlConnection.getInputStream()));

                String inputLine;
                StringBuilder response = new StringBuilder();

                while ((inputLine = bufferedReader.readLine()) != null) {
                    response.append(inputLine);
                }
                bufferedReader.close();

                JSONObject responseWeather = new JSONObject(response.toString());
                String name = responseWeather.getJSONObject("location").getString("region");
                String country = responseWeather.getJSONObject("location").getString("country");
                double lat = responseWeather.getJSONObject("location").getDouble("lat");
                double lon = responseWeather.getJSONObject("location").getDouble("lon");

                // Kunduzgi umumiy ma’lumotlar
                JSONObject dayWeather = responseWeather
                        .getJSONObject("forecast")
                        .getJSONArray("forecastday")
                        .getJSONObject(0);
                double tempC = dayWeather.getJSONObject("day").getDouble("avgtemp_c");
                double minTempC = dayWeather.getJSONObject("day").getDouble("mintemp_c");
                double maxTempC = dayWeather.getJSONObject("day").getDouble("maxtemp_c");
                double windKph = dayWeather.getJSONObject("day").getDouble("maxwind_kph");
                int cloud = dayWeather.getJSONObject("day").getInt("avghumidity");
                String date = dayWeather.getString("date");
                double precipMm = dayWeather.getJSONObject("day").getDouble("totalprecip_mm");
                double rainChance = dayWeather.getJSONObject("day").getDouble("daily_chance_of_rain");

                // Shamol yo'nalishi va tezligi (hour[0] dan olish mumkin)
                JSONObject firstHour = dayWeather.getJSONArray("hour").getJSONObject(0);
                String windDir = firstHour.getString("wind_dir");

                // Quyosh chiqish/botish
                String sunrise = dayWeather.getJSONObject("astro").getString("sunrise");
                String sunset = dayWeather.getJSONObject("astro").getString("sunset");

                // Tavsif
                String conditionText = dayWeather.getJSONObject("day")
                        .getJSONObject("condition").getString("text");

                if (country.equalsIgnoreCase(state)) {
                    // 📄 Foydalanuvchiga chiqarish
                    String format = String.format(
                            "📅 Sana: %s\n" +
                                    "📍 %s, %s (%.2f, %.2f)\n" +
                                    "🌡 Harorat: %.1f°C (min: %.1f°C, max: %.1f°C)\n" +
                                    "💧 Namlik: %d%%\n" +
                                    "💨 Shamol: %.1f km/h, yo‘nalish: %s\n" +
                                    "☔ Yog‘ingarchilik ehtimoli: %.0f%% (%.1f mm)\n" +
                                    "🌅 Quyosh chiqishi: %s\n" +
                                    "🌇 Quyosh botishi: %s\n" +
                                    "📝 Tavsif: %s",
                            date,
                            name, country, lat, lon,
                            tempC, minTempC, maxTempC,
                            cloud,
                            windKph, windDir,
                            rainChance, precipMm,
                            sunrise,
                            sunset,
                            conditionText
                    );
                    sendText(chatId, format);
                } else {
                    sendText(chatId, country + " ❌ bu hudud '" + state + "' hududiga kirmaydi.");
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void sendWeatherButton(Long chatId) {
        SendMessage sendMessage = new SendMessage(chatId.toString(), "Assalomu alaykum! Quyidagilardan birini tanlang");
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        InlineKeyboardButton button1 = new InlineKeyboardButton("Toshkent");
        button1.setCallbackData("WEATHER_Toshkent");

        InlineKeyboardButton button2 = new InlineKeyboardButton("Namangan");
        button2.setCallbackData("WEATHER_NAMANGAN");

        InlineKeyboardButton button3 = new InlineKeyboardButton("Farg'ona");
        button3.setCallbackData("WEATHER_FERGANA");

        InlineKeyboardButton button4 = new InlineKeyboardButton("Andijon");
        button4.setCallbackData("WEATHER_ANDIJON");

        InlineKeyboardButton button5 = new InlineKeyboardButton("Sirdaryo");
        button5.setCallbackData("WEATHER_SIRDARYO");

        InlineKeyboardButton button6 = new InlineKeyboardButton("Jizzax");
        button6.setCallbackData("WEATHER_JIZZAX");

        InlineKeyboardButton button7 = new InlineKeyboardButton("Samarqand");
        button7.setCallbackData("WEATHER_SAMARQAND");

        InlineKeyboardButton button8 = new InlineKeyboardButton("Qashqadaryo");
        button8.setCallbackData("WEATHER_QASHQADARYO");

        InlineKeyboardButton button9 = new InlineKeyboardButton("Surxandaryo");
        button9.setCallbackData("WEATHER_SURXANDARYO");

        InlineKeyboardButton button10 = new InlineKeyboardButton("Navoiy");
        button10.setCallbackData("WEATHER_NAVOIY");

        InlineKeyboardButton button11 = new InlineKeyboardButton("Buxoro");
        button11.setCallbackData("WEATHER_BUXORO");

        InlineKeyboardButton button12 = new InlineKeyboardButton("Xiva");
        button12.setCallbackData("WEATHER_Khorezm");

        rows.add(List.of(button1, button2));
        rows.add(List.of(button3, button4));
        rows.add(List.of(button5, button6));
        rows.add(List.of(button7, button8));
        rows.add(List.of(button9, button10));
        rows.add(List.of(button11, button12));
        rows.addAll(button.getMainInlineMenu());

        markup.setKeyboard(rows);
        sendMessage.setReplyMarkup(markup);
        executeTest(sendMessage);
    }


    private void sendText(Long chatId, String text) {
        SendMessage sendMessage = new SendMessage(chatId.toString(), text);
        executeTest(sendMessage);
    }

    private void executeTest(SendMessage sendMessage) {
        try {
            execute(sendMessage);
        } catch (TelegramApiException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public String getBotToken() {
        return "7855803791:AAHFkYsklga6vOf-uMhMxROgjmNV4N6Ds2E";
    }

    @Override
    public String getBotUsername() {
        return "weather_java_with_sprin_bot";
    }
}
