//! The server that keeps the accounts, and the servers with a certificate authority of their own.
//!
//! `stremio_core` has the address of the accounts API built in. Nothing goes there: those requests
//! are sent to the server the person chose, and fail while there is none.

use std::{collections::HashMap, sync::RwLock, time::Duration};

use http::{uri::Authority, Uri};
use once_cell::sync::Lazy;
use reqwest::{Certificate, Client};
use reqwest_middleware::{ClientBuilder, ClientWithMiddleware};
use serde::Deserialize;

/// Hosts of the services built in the core. Requests to these go to the chosen server or nowhere.
const API_HOSTS: [&str; 2] = ["api.strem.io", "likes.stremio.com"];
/// Services with no counterpart in the server.
const GONE_HOSTS: [&str; 1] = ["link.stremio.com"];

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct Config {
    /// Origin of the server with the accounts: "http://192.168.1.5:11470".
    api: Option<String>,
    /// PEM of the authority of each server with one, by origin: "https://192.168.1.5:12470".
    #[serde(default)]
    authorities: HashMap<String, String>,
}

#[derive(Default)]
struct Servers {
    api: Option<Uri>,
    clients: HashMap<String, ClientWithMiddleware>,
}

static SERVERS: Lazy<RwLock<Servers>> = Lazy::new(Default::default);

fn origin(uri: &Uri) -> Option<String> {
    let (scheme, authority) = (uri.scheme_str()?, uri.authority()?);
    let port = authority
        .port_u16()
        .unwrap_or(if scheme == "https" { 443 } else { 80 });
    Some(format!("{scheme}://{}:{port}", authority.host()).to_lowercase())
}

/// A client that only accepts what `authority` signed: not even a public certificate.
fn client(authority: &str) -> Result<ClientWithMiddleware, String> {
    let authority = Certificate::from_pem(authority.as_bytes()).map_err(|e| e.to_string())?;
    let client = Client::builder()
        .connect_timeout(Duration::from_secs(30))
        .use_rustls_tls()
        .tls_built_in_root_certs(false)
        .add_root_certificate(authority)
        .build()
        .map_err(|e| e.to_string())?;
    Ok(ClientBuilder::new(client).build())
}

/// Replaces everything that was set before. On an error nothing changes.
pub fn set_servers(json: &str) -> Result<(), String> {
    let config = serde_json::from_str::<Config>(json).map_err(|e| e.to_string())?;
    let api = match config.api {
        Some(api) => {
            let api = api.parse::<Uri>().map_err(|e| e.to_string())?;
            origin(&api).ok_or("the address of the server is not complete")?;
            Some(api)
        }
        None => None,
    };
    let mut clients = HashMap::new();
    for (address, authority) in &config.authorities {
        let address = address.parse::<Uri>().map_err(|e| e.to_string())?;
        let origin = origin(&address).ok_or("the address of a server is not complete")?;
        clients.insert(origin, client(authority)?);
    }
    *SERVERS.write().expect("SERVERS write failed") = Servers { api, clients };
    Ok(())
}

/// Where a request really goes.
pub fn route(uri: &Uri) -> Result<Uri, String> {
    let host = uri.host().unwrap_or_default();
    if GONE_HOSTS.contains(&host) {
        return Err("this service does not exist".to_owned());
    }
    if !API_HOSTS.contains(&host) {
        return Ok(uri.to_owned());
    }
    let servers = SERVERS.read().expect("SERVERS read failed");
    let api = servers.api.as_ref().ok_or("no server chosen")?;
    let mut parts = uri.to_owned().into_parts();
    parts.scheme = api.scheme().cloned();
    parts.authority = api.authority().map(Authority::to_owned);
    Uri::from_parts(parts).map_err(|e| e.to_string())
}

/// The client for a server with its own authority.
pub fn client_for(uri: &Uri) -> Option<ClientWithMiddleware> {
    let servers = SERVERS.read().expect("SERVERS read failed");
    servers.clients.get(&origin(uri)?).cloned()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn requests_of_the_api_only_go_to_the_chosen_server() {
        let login = "https://api.strem.io/api/login".parse::<Uri>().unwrap();
        set_servers("{}").unwrap();
        assert!(route(&login).is_err());

        set_servers(r#"{"api":"http://192.168.1.5:11470"}"#).unwrap();
        assert_eq!(
            route(&login).unwrap(),
            "http://192.168.1.5:11470/api/login"
        );
        let likes = "https://likes.stremio.com/api/get_status?a=b&c=d";
        assert_eq!(
            route(&likes.parse().unwrap()).unwrap(),
            "http://192.168.1.5:11470/api/get_status?a=b&c=d"
        );
        assert!(route(&"https://link.stremio.com/api/v2/create".parse().unwrap()).is_err());

        let addon = "https://example.com:8443/manifest.json".parse::<Uri>().unwrap();
        assert_eq!(route(&addon).unwrap(), addon);
        assert!(client_for(&addon).is_none());

        assert!(set_servers(r#"{"api":"192.168.1.5"}"#).is_err());
        assert!(set_servers(r#"{"authorities":{"https://a:1":"none"}}"#).is_err());
        assert!(route(&login).is_ok());
    }
}
