package ua.com.merchik.merchik.retrofit;

import android.os.Build;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.adapter.rxjava3.RxJava3CallAdapterFactory;
import retrofit2.converter.gson.GsonConverterFactory;
import ua.com.merchik.merchik.BuildConfig;

public class RetrofitBuilder {

    private static RetrofitBuilder INSTANCE = new RetrofitBuilder();
    private static final String BASE_URL = "https://merchik.net/";  // android 8+
    private static final String BASE_URL_OLD = "http://merchik.net/";   // old android

    private static final String TEST_URL = "https://mer.astraliens.dev";
    // test
//    private static final String BASE_URL_OLD = "http://merchik.net/";
//    private static final String BASE_URL = "https://merchik.com.ua/";
//    private static final String BASE_URL = "http://merchik.alien/";merchik.com.ua/matest.php

    public static String contentType = "application/json";

    private MyCookieJar cookie = new MyCookieJar();

    private RetrofitInterface interfaceAPI;
    private RetrofitInterface silentInterfaceAPI;

    private RetrofitInterface interfaceAPIforImage;


    private static volatile boolean serverStatus;//todo add int interConnection
    private static volatile boolean serverStatusKnown;
    private static long serverTime;

    private final int MAX_CONCURRENT_REQUESTS = 12; // Ограничиваем до 12 одновременных запросов
    private final ExecutorService executorService = Executors.newFixedThreadPool(MAX_CONCURRENT_REQUESTS);
    private final ExecutorService executorServiceForImage = Executors.newFixedThreadPool(8);

    private RetrofitBuilder() {
        // было 29.11.23.
//        Gson gson = new GsonBuilder()
//                .setLenient()
//                .setDateFormat("yyyy-MM-dd")
//                .create();

        // стало
        GsonBuilder gsonBuilder = new GsonBuilder()
                .setLenient()
                .setDateFormat("yyyy-MM-dd");

        // Регистрация пользовательского адаптера для Date
        gsonBuilder.registerTypeAdapter(Date.class, new CustomDateTypeAdapter());
        gsonBuilder.registerTypeAdapter(String.class, new CleanStringAdapter());
        gsonBuilder.registerTypeAdapterFactory(new RpDownloadFaceCapture());
        gsonBuilder.registerTypeAdapter(Long.class, new FlexibleLongTypeAdapter(null));
        gsonBuilder.registerTypeAdapter(long.class, new FlexibleLongTypeAdapter(0L));
        gsonBuilder.registerTypeAdapter(Integer.class, new FlexibleIntegerTypeAdapter(null));
        gsonBuilder.registerTypeAdapter(int.class, new FlexibleIntegerTypeAdapter(0));


        Gson gson = gsonBuilder.create();

        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
//        loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BODY); // Логирует тела запросов и ответов

        if (BuildConfig.DEBUG) {
            loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BASIC);
        } else {
            loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.NONE);
        }


        OkHttpClient.Builder httpClientBuilder = new OkHttpClient.Builder();
        httpClientBuilder.eventListenerFactory(ExchangeRequestTiming::listener);
        httpClientBuilder.addInterceptor(ExchangeRequestTiming::dispatch);
        httpClientBuilder.addInterceptor(new TimeoutInterceptor());
//        httpClientBuilder.addInterceptor(new HtmlEntityInterceptor());
        httpClientBuilder.addInterceptor(new StateErrorBroadcastInterceptor());

//        httpClientBuilder.addInterceptor(new ChuckerInterceptor(MyApplication.getAppContext()));

        httpClientBuilder.addInterceptor(loggingInterceptor);

//        httpClientBuilder.addInterceptor(chain -> {
//            Request originalRequest = chain.request();
//            // Не добавляем заголовок, если он уже есть
//            if (originalRequest.header("Accept-Encoding") == null) {
//                Request requestWithGzip = originalRequest.newBuilder()
//                        .header("Accept-Encoding", "gzip")
//                        .header("Content-Type", "application/json")
//                        .header("Accept", "application/json")
//                        .build();
//                return chain.proceed(requestWithGzip);
//            }
//
//            return chain.proceed(originalRequest);
//        });

        httpClientBuilder.cookieJar(cookie)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(40, TimeUnit.SECONDS)
                .writeTimeout(40, TimeUnit.SECONDS);

        httpClientBuilder.dispatcher(new Dispatcher(executorService));

        OkHttpClient client = httpClientBuilder
                .build();

        String url = "";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            url = BASE_URL;
//            url = TEST_URL;
        }else {
            url = BASE_URL_OLD;
        }

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(url)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .addCallAdapterFactory(new ExchangeCallAdapterFactory())
                .addCallAdapterFactory(RxJava3CallAdapterFactory.create())
                .callFactory(ExchangeRequestTiming.calls(client))
                .build();

        Dispatcher imageDispatcher = new Dispatcher(Executors.newFixedThreadPool(8));
        imageDispatcher.setMaxRequests(12);
        imageDispatcher.setMaxRequestsPerHost(8);

        OkHttpClient imageClient = new OkHttpClient.Builder()
//                .dispatcher(imageDispatcher)
//                .dispatcher(new Dispatcher(executorServiceForImage))
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .eventListenerFactory(ExchangeRequestTiming::listener)
                .addInterceptor(ExchangeRequestTiming::dispatch)
                .build();


        Retrofit retrofitForImage = new Retrofit.Builder()
                .baseUrl(url)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .addCallAdapterFactory(RxJava3CallAdapterFactory.create())
                .callFactory(ExchangeRequestTiming.calls(imageClient))
                .build();


        interfaceAPI = retrofit.create(RetrofitInterface.class);
        // Background diagnostics must not display global server-error dialogs.
        OkHttpClient.Builder silentClient = client.newBuilder();
        silentClient.interceptors().removeIf(interceptor -> interceptor instanceof StateErrorBroadcastInterceptor);
        silentInterfaceAPI = retrofit.newBuilder().callFactory(ExchangeRequestTiming.calls(silentClient.build()))
                .build().create(RetrofitInterface.class);
        interfaceAPIforImage = retrofitForImage.create(RetrofitInterface.class);
    }


    public static RetrofitInterface getRetrofitInterface() {
        return INSTANCE.interfaceAPI;
    }

    public static RetrofitInterface getSilentRetrofitInterface() {
        return INSTANCE.silentInterfaceAPI;
    }

    public static RetrofitInterface getRetrofitInterfaceForImage() {
        return INSTANCE.interfaceAPIforImage;
    }


    public static RetrofitInterface getRetrofitInterfaceUploadPhoto() {
        return INSTANCE.interfaceAPI;
    }

    //==============================================================================================

    public static void setServerStatusUI(boolean status) {

        serverStatus = status;
        serverStatusKnown = true;
    }

    public static boolean hasServerStatusUI() {
        return serverStatusKnown;
    }

    public static boolean getServerStatusUI() {
        return serverStatus;
    }

    public static void setServerTime(long time) {
        serverTime = time * 1000;
    }

    public static long getServerTime() {
        return serverTime;
    }




    /*
     * 17.03.2021
     * Конвертация POJO в JSON для дальнейшей отправки на сервер
     * */
//    new Gson().fromJson(new Gson().toJson(data), JsonObject.class);


}
