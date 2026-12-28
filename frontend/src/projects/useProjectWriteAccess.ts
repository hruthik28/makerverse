import { useEffect, useState } from 'react';
import { getSharing } from '../api/sharedClient';

// Existing studio revisions remain owner-written. Failed or stale lookups deny writes.
export function useProjectWriteAccess(projectId: string | null | undefined) {
  const [access, setAccess] = useState<{ id: string; owner: boolean } | null>(null);
  useEffect(() => {
    if (!projectId) return;
    const controller = new AbortController();
    getSharing(projectId, controller.signal)
      .then(sharing => { if (!controller.signal.aborted) setAccess({ id: projectId, owner: sharing.role === 'OWNER' }); })
      .catch(() => { if (!controller.signal.aborted) setAccess({ id: projectId, owner: false }); });
    return () => controller.abort();
  }, [projectId]);
  return !projectId || (access?.id === projectId && access.owner);
}
