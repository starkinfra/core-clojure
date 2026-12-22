(ns core-clojure.user.api-client
  (:require [core-clojure.user.user :refer [validate]]))

(defn- access-id [id workspace-id]
  (if (empty? (str workspace-id))
    (str "api-client/" id)
    (str "api-client/" id "/workspace/" workspace-id)))


(defn api-client
  ([environment id private-key]
   (api-client environment id private-key nil))
  ([environment id private-key workspace-id]
   (validate private-key environment)
   {:environment environment
    :id id
    :private-key private-key
    :access-id (access-id id workspace-id)
    :workspace-id workspace-id
    :type "api-client"}))

(defn api-client-replace [api-client workspace-id]
  (assoc api-client
         :workspace-id workspace-id
         :access-id (access-id (:id api-client) workspace-id)))
