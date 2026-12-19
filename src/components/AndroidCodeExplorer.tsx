import { useMemo, useState } from 'react';
import { Check, Copy, Search } from 'lucide-react';
import { ANDROID_PROJECT_FILES } from '../data/androidProjectFiles';

export function AndroidCodeExplorer() {
  const [query, setQuery] = useState('');
  const [selectedPath, setSelectedPath] = useState(
    'android-project/app/src/main/java/com/joybeat/companion/ui/JoybeatApp.kt'
  );
  const [copied, setCopied] = useState(false);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return ANDROID_PROJECT_FILES;
    return ANDROID_PROJECT_FILES.filter((f) => f.path.toLowerCase().includes(q));
  }, [query]);

  const activeFile =
    ANDROID_PROJECT_FILES.find((f) => f.path === selectedPath) ?? filtered[0] ?? ANDROID_PROJECT_FILES[0];

  const handleCopy = async () => {
    if (!activeFile) return;
    try {
      await navigator.clipboard.writeText(activeFile.content);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  return (
    <div className="overflow-hidden rounded-2xl border border-[#242f3e] bg-[#121821]">
      <div className="grid lg:grid-cols-[290px_1fr]">
        {/* File Tree */}
        <div className="border-b border-[#242f3e] lg:border-r lg:border-b-0">
          <div className="flex items-center gap-2 border-b border-[#242f3e] px-3.5 py-2.5">
            <Search className="h-4 w-4 text-slate-500 shrink-0" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Filter project files..."
              className="w-full bg-transparent text-[13px] text-slate-200 placeholder:text-slate-500 focus:outline-none"
            />
          </div>
          <div className="max-h-[460px] overflow-y-auto p-2 space-y-0.5">
            {filtered.map((file) => {
              const short = file.path.replace(/^android-project\//, '');
              const isSelected = activeFile?.path === file.path;
              return (
                <button
                  key={file.path}
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`block w-full truncate rounded-lg px-2.5 py-1.5 text-left font-mono text-[11.5px] transition-colors cursor-pointer ${
                    isSelected
                      ? 'bg-[#2EC4B6]/15 text-[#2EC4B6]'
                      : 'text-slate-400 hover:bg-[#1a2230] hover:text-slate-200'
                  }`}
                  title={short}
                >
                  {short}
                </button>
              );
            })}
            {filtered.length === 0 && (
              <div className="px-3 py-6 text-center text-[12px] text-slate-500">
                No matching files
              </div>
            )}
          </div>
        </div>

        {/* Code Viewer */}
        <div className="flex min-w-0 flex-col">
          <div className="flex items-center justify-between gap-4 border-b border-[#242f3e] px-4 py-2.5">
            <span className="truncate font-mono text-[12px] text-slate-300">
              {activeFile?.path}
            </span>
            <button
              type="button"
              onClick={handleCopy}
              className="flex shrink-0 items-center gap-1.5 rounded-lg border border-[#242f3e] bg-[#18202b] px-3 py-1.5 text-[12px] font-medium text-slate-200 transition-colors hover:border-[#2EC4B6]/60 cursor-pointer whitespace-nowrap"
            >
              {copied ? <Check className="h-3.5 w-3.5 text-[#22C55E]" /> : <Copy className="h-3.5 w-3.5" />}
              {copied ? 'Copied' : 'Copy'}
            </button>
          </div>
          <pre className="max-h-[460px] overflow-auto bg-[#0c1118] p-4 font-mono text-[12px] leading-relaxed text-slate-300">
            <code>{activeFile?.content}</code>
          </pre>
        </div>
      </div>
    </div>
  );
}
