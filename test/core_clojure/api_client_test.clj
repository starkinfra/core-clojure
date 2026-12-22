(ns core-clojure.api-client-test
  (:require [clj-http.client :as client]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [core-clojure.key :refer [create-key]]
            [core-clojure.user.api-client :refer [api-client api-client-replace]]
            [core-clojure.user.project :refer [project]]
            [core-clojure.utils.request :refer [fetch]])
  (:import [com.starkbank.ellipticcurve Ecdsa PublicKey Signature]
           [com.starkbank.ellipticcurve.utils ByteString]))

;; Only the outgoing HTTP call (clj-http.client/get) is replaced: signing, headers and payload building run for real.

(def user-id "5656565656565656")
(def workspace-id "4848484848484848")

(defn- fetch-recording
  "Runs fetch with a fake clj-http get that answers `reply`, recording each request in `recorded`."
  [user recorded reply]
  (with-redefs [client/get (fn [url options]
                             (swap! recorded conj {:url url :options options})
                             (if (>= (:status reply) 400)
                               (throw (ex-info "" reply))
                               reply))]
    (fetch "infra" "0.0.0" user :get "issuing-card" {:holder-name "Tony Stark"} {} "v2" "en-US" 15 "" true)))

(defn- sent-options [user]
  (let [recorded (atom [])]
    (fetch-recording user recorded {:status 200 :body "{}"})
    (:options (first @recorded))))

(defn- sent-access-id [user]
  (get-in (sent-options user) [:headers "Access-Id"]))

(deftest api-client-access-id-without-workspace
  (testing "missing, nil and empty workspace-id"
    (let [private-key (:privatePem (create-key))]
      (doseq [user [(api-client "sandbox" user-id private-key)
                    (api-client "sandbox" user-id private-key nil)
                    (api-client "sandbox" user-id private-key "")]]
        (is (= (str "api-client/" user-id) (:access-id user)))
        (is (= (str "api-client/" user-id) (sent-access-id user)))))))

(deftest api-client-access-id-with-workspace
  (testing "the workspace travels in the Access-Id"
    (let [user (api-client "sandbox" user-id (:privatePem (create-key)) workspace-id)]
      (is (= (str "api-client/" user-id "/workspace/" workspace-id) (sent-access-id user))))))

(deftest api-client-signs-the-access-id-it-sends
  (testing "the signed message starts with the complete Access-Id"
    (let [{:keys [privatePem publicPem]} (create-key)
          {:keys [headers body]} (sent-options (api-client "sandbox" user-id privatePem workspace-id))
          message (str "api-client/" user-id "/workspace/" workspace-id ":" (get headers "Access-Time") ":" body)
          signature (Signature/fromBase64 (ByteString. (.getBytes (get headers "Access-Signature"))))]
      (is (= "{\"holderName\":\"Tony Stark\"}" body))
      (is (Ecdsa/verify message signature (PublicKey/fromPem publicPem))))))

(deftest api-client-replace-returns-a-new-api-client
  (testing "the new workspace is in the returned map and the original stays the same"
    (let [private-key (:privatePem (create-key))
          original (api-client "sandbox" user-id private-key workspace-id)
          replaced (api-client-replace original "1234123412341234")]
      (is (= {:environment "sandbox"
              :id user-id
              :private-key private-key
              :access-id (str "api-client/" user-id "/workspace/1234123412341234")
              :workspace-id "1234123412341234"
              :type "api-client"}
             replaced))
      (is (= (api-client "sandbox" user-id private-key workspace-id) original))
      (is (= (:access-id replaced) (sent-access-id replaced))))))

(deftest organization-access-id-with-workspace
  (testing "the workspace travels in the Access-Id"
    (is (= (str "organization/" user-id "/workspace/" workspace-id)
           (sent-access-id {:environment "sandbox"
                            :id user-id
                            :private-key (:privatePem (create-key))
                            :workspace-id workspace-id
                            :type "organization"})))))

(deftest access-id-without-workspace-stays-the-same
  (testing "project and organization"
    (let [private-key (:privatePem (create-key))
          organization {:environment "sandbox"
                        :id user-id
                        :private-key private-key
                        :type "organization"}]
      (is (= (str "project/" user-id) (sent-access-id (project "sandbox" user-id private-key))))
      (is (= (str "organization/" user-id) (sent-access-id organization)))
      (is (= (str "organization/" user-id) (sent-access-id (assoc organization :workspace-id nil))))
      (is (= (str "organization/" user-id) (sent-access-id (assoc organization :workspace-id "")))))))

(deftest api-client-rejects-invalid-credentials
  (testing "invalid private key"
    (is (thrown-with-msg? IllegalArgumentException
                          #"^private_key must be valid secp256k1 ECDSA string in pem format$"
                          (api-client "sandbox" user-id "invalid"))))
  (testing "invalid environment"
    (is (thrown-with-msg? IllegalArgumentException
                          #"^environment must be either production or sandbox$"
                          (api-client "development" user-id (:privatePem (create-key)))))))

(deftest api-client-raises-the-api-error
  (testing "the request is sent and a 400 from the API is thrown with its error list"
    (let [recorded (atom [])
          user (api-client "sandbox" user-id (:privatePem (create-key)) workspace-id)
          error (try
                  (fetch-recording user recorded
                                   {:status 400
                                    :body "{\"errors\": [{\"code\": \"invalidAccessId\", \"message\": \"Access-Id is not valid\"}]}"})
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
      (is (= 1 (count @recorded)))
      (is (str/ends-with? (:url (first @recorded)) "/v2/issuing-card"))
      (is (= {:errors [{:code "invalidAccessId" :message "Access-Id is not valid"}]} (ex-data error))))))
