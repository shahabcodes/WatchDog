//! Windows accounts: whose this PC time is, where they are signed in, and starting programs there.

use crate::keeper::{Host, Part};
use crate::{AGENT, DATA, FIRST, PIPE, WINDOW};
use std::ffi::{OsStr, c_void};
use std::io;
use std::os::windows::ffi::OsStrExt;
use std::os::windows::io::{AsRawHandle, FromRawHandle, OwnedHandle};
use std::path::{Path, PathBuf};
use windows::Win32::Foundation::{CloseHandle, HANDLE, HLOCAL, LocalFree};
use windows::Win32::NetworkManagement::NetManagement::{
    LOCALGROUP_MEMBERS_INFO_0, MAX_PREFERRED_LENGTH, NetApiBufferFree, NetLocalGroupGetMembers,
};
use windows::Win32::Security::Authorization::ConvertSidToStringSidW;
use windows::Win32::Security::{
    CreateWellKnownSid, DuplicateTokenEx, GetTokenInformation, LookupAccountNameW, LookupAccountSidW, PSID,
    SID_NAME_USE, SecurityImpersonation, SetTokenInformation, TOKEN_ALL_ACCESS, TOKEN_USER, TokenPrimary,
    TokenSessionId, TokenUser, WinBuiltinAdministratorsSid,
};
use windows::Win32::System::Com::CoTaskMemFree;
use windows::Win32::System::Environment::{CreateEnvironmentBlock, DestroyEnvironmentBlock};
use windows::Win32::System::JobObjects::{
    AssignProcessToJobObject, CreateJobObjectW, JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE,
    JOBOBJECT_EXTENDED_LIMIT_INFORMATION, JobObjectExtendedLimitInformation, SetInformationJobObject,
};
use windows::Win32::System::RemoteDesktop::{
    WTS_CURRENT_SERVER_HANDLE, WTS_SESSION_INFOW, WTSEnumerateSessionsW, WTSFreeMemory, WTSGetActiveConsoleSessionId,
    WTSQueryUserToken,
};
use windows::Win32::System::Threading::{
    CREATE_NEW_PROCESS_GROUP, CREATE_UNICODE_ENVIRONMENT, CreateProcessAsUserW, GetCurrentProcess, OpenProcessToken,
    PROCESS_INFORMATION, STARTUPINFOW,
};
use windows::Win32::UI::Shell::{FOLDERID_RoamingAppData, KF_FLAG_DEFAULT, SHGetKnownFolderPath};
use windows::core::{HSTRING, PCWSTR, PWSTR};

fn owned(h: HANDLE) -> OwnedHandle {
    // Only for handles that were just made and belong to nobody else.
    unsafe { OwnedHandle::from_raw_handle(h.0) }
}

fn raw(h: &OwnedHandle) -> HANDLE {
    HANDLE(h.as_raw_handle())
}

fn text_of(sid: PSID) -> io::Result<String> {
    let mut text = PWSTR::null();
    unsafe {
        ConvertSidToStringSidW(sid, &mut text)?;
        let made = text.to_string().map_err(io::Error::other);
        LocalFree(Some(HLOCAL(text.0.cast())));
        made
    }
}

/// The account that [token] belongs to, as Windows numbers it ("S-1-5-21-…").
fn sid_of(token: &OwnedHandle) -> io::Result<String> {
    let mut room = [0u64; 32];
    let mut len = 0;
    unsafe {
        let into = Some(room.as_mut_ptr().cast::<c_void>());
        GetTokenInformation(raw(token), TokenUser, into, size_of_val(&room) as u32, &mut len)?;
        text_of((*room.as_ptr().cast::<TOKEN_USER>()).User.Sid)
    }
}

fn token_at(session: u32) -> io::Result<OwnedHandle> {
    let mut token = HANDLE::default();
    unsafe { WTSQueryUserToken(session, &mut token) }?;
    Ok(owned(token))
}

/// Where [account] is signed in on this PC.
fn session_of(account: &str) -> Option<u32> {
    let (mut all, mut n) = (std::ptr::null_mut::<WTS_SESSION_INFOW>(), 0);
    unsafe { WTSEnumerateSessionsW(Some(WTS_CURRENT_SERVER_HANDLE), 0, 1, &mut all, &mut n) }.ok()?;
    let ids: Vec<u32> = unsafe { std::slice::from_raw_parts(all, n as usize) }
        .iter()
        .map(|s| s.SessionId)
        .collect();
    unsafe { WTSFreeMemory(all.cast()) };
    ids.into_iter()
        .find(|id| token_at(*id).and_then(|t| sid_of(&t)).is_ok_and(|s| s == account))
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Account {
    pub sid: String,
    /// "PC\Adam".
    pub name: String,
}

/// The account called [name] on this PC.
pub fn called(name: &str) -> io::Result<Account> {
    let mut sid = [0u64; 16];
    let mut domain = [0u16; 256];
    let (mut sid_len, mut domain_len) = (size_of_val(&sid) as u32, domain.len() as u32);
    let mut kind = SID_NAME_USE::default();
    let place = PSID(sid.as_mut_ptr().cast());
    unsafe {
        LookupAccountNameW(
            PCWSTR::null(),
            &HSTRING::from(name),
            Some(place),
            &mut sid_len,
            Some(PWSTR(domain.as_mut_ptr())),
            &mut domain_len,
            &mut kind,
        )?;
        named(place)
    }
}

fn named(sid: PSID) -> io::Result<Account> {
    let (mut name, mut domain) = ([0u16; 256], [0u16; 256]);
    let (mut a, mut b) = (name.len() as u32, domain.len() as u32);
    let mut kind = SID_NAME_USE::default();
    unsafe {
        let (n, d) = (PWSTR(name.as_mut_ptr()), PWSTR(domain.as_mut_ptr()));
        LookupAccountSidW(PCWSTR::null(), sid, Some(n), &mut a, Some(d), &mut b, &mut kind)?;
    }
    let text = |t: &[u16], n: u32| String::from_utf16_lossy(&t[..n as usize]);
    Ok(Account {
        sid: text_of(sid)?,
        name: format!("{}\\{}", text(&domain, b), text(&name, a)),
    })
}

/// Whoever is signed in at the screen. During setup that is the child, even when a parent typed
/// their own administrator password.
pub fn at_the_screen() -> io::Result<Account> {
    use windows::Win32::System::RemoteDesktop::{WTSDomainName, WTSQuerySessionInformationW, WTSUserName};
    let session = unsafe { WTSGetActiveConsoleSessionId() };
    let ask = |what| {
        let (mut text, mut len) = (PWSTR::null(), 0);
        unsafe {
            WTSQuerySessionInformationW(Some(WTS_CURRENT_SERVER_HANDLE), session, what, &mut text, &mut len)?;
            let made = text.to_string().map_err(io::Error::other);
            WTSFreeMemory(text.0.cast());
            made
        }
    };
    let (domain, name) = (ask(WTSDomainName)?, ask(WTSUserName)?);
    if name.is_empty() {
        return Err(io::Error::other("nobody is signed in"));
    }
    called(&format!("{domain}\\{name}"))
}

/// Can change anything on this PC, and so also take Okiddo Kids off it.
pub fn is_administrator(account: &str) -> bool {
    let mut sid = [0u64; 16];
    let mut len = size_of_val(&sid) as u32;
    let place = PSID(sid.as_mut_ptr().cast());
    if unsafe { CreateWellKnownSid(WinBuiltinAdministratorsSid, None, Some(place), &mut len) }.is_err() {
        return false;
    }
    // The group has another name in another language.
    let Ok(group) = named(place) else { return false };
    let group = HSTRING::from(group.name.rsplit('\\').next().unwrap_or_default());
    let (mut all, mut n, mut total) = (std::ptr::null_mut::<u8>(), 0, 0);
    unsafe {
        let most = MAX_PREFERRED_LENGTH;
        if NetLocalGroupGetMembers(PCWSTR::null(), &group, 0, &mut all, most, &mut n, &mut total, None) != 0 {
            return false;
        }
        let members = std::slice::from_raw_parts(all.cast::<LOCALGROUP_MEMBERS_INFO_0>(), n as usize);
        let found = members
            .iter()
            .any(|m| text_of(m.lgrmi0_sid).is_ok_and(|s| s == account));
        NetApiBufferFree(Some(all.cast()));
        found
    }
}

fn wide(text: impl AsRef<OsStr>) -> Vec<u16> {
    text.as_ref().encode_wide().chain([0]).collect()
}

fn roaming_of(token: &OwnedHandle) -> Option<PathBuf> {
    unsafe {
        let at = SHGetKnownFolderPath(&FOLDERID_RoamingAppData, KF_FLAG_DEFAULT, Some(raw(token))).ok()?;
        let text = at.to_string().ok();
        CoTaskMemFree(Some(at.0.cast()));
        text.map(PathBuf::from)
    }
}

/// This program's own rights (Windows itself), but on the screen of [session].
fn ourselves_at(session: u32) -> io::Result<OwnedHandle> {
    unsafe {
        let mut mine = HANDLE::default();
        OpenProcessToken(GetCurrentProcess(), TOKEN_ALL_ACCESS, &mut mine)?;
        let mine = owned(mine);
        let mut copy = HANDLE::default();
        DuplicateTokenEx(
            raw(&mine),
            TOKEN_ALL_ACCESS,
            None,
            SecurityImpersonation,
            TokenPrimary,
            &mut copy,
        )?;
        let copy = owned(copy);
        let to = (&raw const session).cast::<c_void>();
        SetTokenInformation(raw(&copy), TokenSessionId, to, size_of::<u32>() as u32)?;
        Ok(copy)
    }
}

fn launch(
    token: &OwnedHandle,
    words: &[&OsStr],
    folder: &Path,
    surroundings: *const c_void,
) -> io::Result<OwnedHandle> {
    let mut line: Vec<u16> = Vec::new();
    for w in words {
        // Every word comes from setup and holds no quotes.
        line.extend("\"".encode_utf16().chain(w.encode_wide()).chain("\" ".encode_utf16()));
    }
    line.push(0);
    let mut desktop = wide("winsta0\\default");
    let start = STARTUPINFOW {
        cb: size_of::<STARTUPINFOW>() as u32,
        lpDesktop: PWSTR(desktop.as_mut_ptr()),
        ..Default::default()
    };
    let mut made = PROCESS_INFORMATION::default();
    let (exe, folder) = (wide(words[0]), wide(folder));
    unsafe {
        CreateProcessAsUserW(
            Some(raw(token)),
            PCWSTR(exe.as_ptr()),
            Some(PWSTR(line.as_mut_ptr())),
            None,
            None,
            false,
            CREATE_UNICODE_ENVIRONMENT | CREATE_NEW_PROCESS_GROUP,
            Some(surroundings),
            PCWSTR(folder.as_ptr()),
            &start,
            &mut made,
        )?;
        let _ = CloseHandle(made.hThread);
    }
    Ok(owned(made.hProcess))
}

/// Programs put in here end with this one, so there are never two that keep the rules.
pub struct Together(OwnedHandle);

impl Together {
    pub fn new() -> io::Result<Self> {
        let mut limits = JOBOBJECT_EXTENDED_LIMIT_INFORMATION::default();
        limits.BasicLimitInformation.LimitFlags = JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE;
        unsafe {
            let job = owned(CreateJobObjectW(None, PCWSTR::null())?);
            let kind = JobObjectExtendedLimitInformation;
            let size = size_of_val(&limits) as u32;
            SetInformationJobObject(raw(&job), kind, (&raw const limits).cast(), size)?;
            Ok(Self(job))
        }
    }

    pub fn add(&self, program: &OwnedHandle) {
        let _ = unsafe { AssignProcessToJobObject(raw(&self.0), raw(program)) };
    }
}

/// The real PC, as the service sees it.
pub struct Pc {
    /// Whom it looks after.
    pub account: String,
    pub folder: PathBuf,
    pub together: Together,
    pub updates: crate::update::When,
}

impl Pc {
    fn start_ours(&self, words: &[&OsStr], session: u32) -> io::Result<OwnedHandle> {
        let child = token_at(session)?;
        let mut around: Vec<u16> = Vec::new();
        let ours = std::env::vars_os().filter(|(k, _)| k != "OKIDDO_ROAMING");
        for (k, v) in ours.chain(roaming_of(&child).map(|r| ("OKIDDO_ROAMING".into(), r.into_os_string()))) {
            around.extend(
                k.encode_wide()
                    .chain([u16::from(b'=')])
                    .chain(v.encode_wide())
                    .chain([0]),
            );
        }
        around.push(0);
        launch(&ourselves_at(session)?, words, &self.folder, around.as_ptr().cast())
    }
}

impl Host for Pc {
    fn session(&self) -> Option<u32> {
        session_of(&self.account)
    }

    fn start(&self, part: Part, session: u32) -> io::Result<OwnedHandle> {
        let data = self.folder.join(DATA);
        let program = match part {
            Part::Agent => {
                let exe = self.folder.join(AGENT);
                self.start_ours(&[exe.as_os_str(), data.as_os_str(), PIPE.as_ref()], session)?
            }
            Part::Window => {
                let exe = self.folder.join(WINDOW);
                let first = std::fs::remove_file(data.join(FIRST)).is_ok();
                let mut words = vec![exe.as_os_str(), PIPE.as_ref()];
                if !first {
                    words.push("--quiet".as_ref());
                }
                let child = token_at(session)?;
                let mut around = std::ptr::null_mut();
                unsafe { CreateEnvironmentBlock(&mut around, Some(raw(&child)), false) }?;
                let made = launch(&child, &words, &self.folder, around);
                let _ = unsafe { DestroyEnvironmentBlock(around) };
                made?
            }
        };
        self.together.add(&program);
        Ok(program)
    }

    fn chores(&mut self, session: Option<u32>) -> std::time::Duration {
        let (due, next) = self.updates.look();
        if let (true, Some(session)) = (due, session) {
            // On the child's screen, so that it can see whether a game fills it. Not kept together
            // with the others: it puts the new version in after they have stopped.
            let exe = self.folder.join(crate::GUARD);
            let _ = self.start_ours(&[exe.as_os_str(), "update".as_ref()], session);
        }
        next
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_account_at_the_screen_is_found_by_name_too() {
        let me = at_the_screen().unwrap();
        assert!(me.sid.starts_with("S-1-"), "{me:?}");
        assert_eq!(called(&me.name).unwrap(), me);
        assert!(called("no such account here").is_err());
        assert!(!is_administrator("S-1-5-21-1-2-3-4"));
    }
}
